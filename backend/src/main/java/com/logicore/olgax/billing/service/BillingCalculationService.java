package com.logicore.olgax.billing.service;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.billing.dto.LineItemRequest;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Discount;
import com.logicore.olgax.billing.entity.PricingItem;
import com.logicore.olgax.billing.entity.Tax;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.billing.repository.DiscountRepository;
import com.logicore.olgax.billing.repository.PricingItemRepository;
import com.logicore.olgax.billing.repository.TaxRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
/** Provides BillingCalculation billing operations. */
public class BillingCalculationService {

    private static final int CURRENCY_SCALE = 2;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final ClientRepository clientRepository;
    private final PricingItemRepository pricingItemRepository;
    private final DiscountRepository discountRepository;
    private final TaxRepository taxRepository;
    private final DiscountEngine discountEngine;

    public BillingCalculationService(
            ClientRepository clientRepository,
            PricingItemRepository pricingItemRepository,
            DiscountRepository discountRepository,
            TaxRepository taxRepository,
            DiscountEngine discountEngine) {
        this.clientRepository = clientRepository;
        this.pricingItemRepository = pricingItemRepository;
        this.discountRepository = discountRepository;
        this.taxRepository = taxRepository;
        this.discountEngine = discountEngine;
    }

    public Calculation calculate(
            Organization organization,
            Long clientId,
            List<LineItemRequest> requestedItems,
            Long discountId,
            Long taxId,
            LocalDate calculationDate,
            boolean earlyPaymentEligible) {
        Long organizationId = organization.getId();
        Client client = clientRepository.findByIdAndOrganizationId(clientId, organizationId)
                .filter(Client::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Client", "id", clientId));
        List<CalculatedLine> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        int totalQuantity = 0;
        for (LineItemRequest requested : requestedItems) {
            PricingItem pricingItem = null;
            BigDecimal unitPrice = requested.unitPrice();
            if (requested.pricingItemId() != null) {
                pricingItem = pricingItemRepository
                        .findByIdAndOrganizationId(requested.pricingItemId(), organizationId)
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Pricing item", "id", requested.pricingItemId()));
                if (!pricingItem.isActive()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Inactive catalog items cannot be invoiced");
                }
                unitPrice = pricingItem.getBasePrice();
            }
            unitPrice = unitPrice.setScale(4, RoundingMode.HALF_UP);
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(requested.quantity()))
                    .setScale(CURRENCY_SCALE, RoundingMode.HALF_UP);
            lines.add(new CalculatedLine(
                    pricingItem, requested.description().trim(), requested.quantity(), unitPrice, lineTotal));
            subtotal = subtotal.add(lineTotal);
            totalQuantity += requested.quantity();
        }
        subtotal = subtotal.setScale(CURRENCY_SCALE, RoundingMode.HALF_UP);

        Discount discount = discountId == null ? null : discountRepository
                .findByIdAndOrganizationId(discountId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Discount", "id", discountId));
        if (discount != null && !discount.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Inactive discounts cannot be applied");
        }
        BigDecimal discountTotal = discountEngine.calculate(
                discount, subtotal, totalQuantity, calculationDate, earlyPaymentEligible);

        Tax tax = taxId == null
                ? taxRepository.findFirstByOrganizationIdAndIsDefaultTrue(organizationId).orElse(null)
                : taxRepository.findByIdAndOrganizationId(taxId, organizationId)
                        .orElseThrow(() -> new ResourceNotFoundException("Tax", "id", taxId));
        BigDecimal taxableAmount = subtotal.subtract(discountTotal).max(BigDecimal.ZERO);
        BigDecimal taxTotal = tax == null ? BigDecimal.ZERO.setScale(CURRENCY_SCALE, RoundingMode.HALF_UP)
                : taxableAmount.multiply(tax.getRate()).divide(HUNDRED, CURRENCY_SCALE, RoundingMode.HALF_UP);
        BigDecimal grandTotal = taxableAmount.add(taxTotal).setScale(CURRENCY_SCALE, RoundingMode.HALF_UP);
        return new Calculation(
                client,
                lines,
                subtotal,
                discountTotal,
                discountTotal.signum() > 0 && discount != null ? discount.getName() : null,
                taxTotal,
                tax == null ? null : tax.getName(),
                tax == null ? null : tax.getRate(),
                grandTotal);
    }

/** Provides CalculatedLine billing operations. */
    public record CalculatedLine(
            PricingItem pricingItem,
            String description,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal lineTotal) {
    }

/** Provides Calculation billing operations. */
    public record Calculation(
            Client client,
            List<CalculatedLine> lines,
            BigDecimal subtotal,
            BigDecimal discountTotal,
            String discountLabel,
            BigDecimal taxTotal,
            String taxLabel,
            BigDecimal taxRate,
            BigDecimal grandTotal) {
    }
}
