package com.logicore.olgax.billing.service;

import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.auth.service.AuditLogService;
import com.logicore.olgax.billing.dto.DiscountDto;
import com.logicore.olgax.billing.dto.PricingItemDto;
import com.logicore.olgax.billing.dto.PricingRecommendationResponse;
import com.logicore.olgax.billing.dto.TaxDto;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Discount;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.entity.InvoiceItem;
import com.logicore.olgax.billing.entity.PricingItem;
import com.logicore.olgax.billing.entity.Tax;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.billing.repository.DiscountRepository;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.billing.repository.PricingItemRepository;
import com.logicore.olgax.billing.repository.TaxRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Provides the pricing catalog service service for the Billing module.
 *
 * @author Olgax development team
 */
@Service
public class PricingCatalogService {

    private final UserRepository userRepository;
    private final ClientRepository clientRepository;
    private final PricingItemRepository pricingItemRepository;
    private final DiscountRepository discountRepository;
    private final TaxRepository taxRepository;
    private final InvoiceRepository invoiceRepository;
    private final AuditLogService auditLogService;
    private final DiscountEngine discountEngine;

    public PricingCatalogService(
            UserRepository userRepository,
            ClientRepository clientRepository,
            PricingItemRepository pricingItemRepository,
            DiscountRepository discountRepository,
            TaxRepository taxRepository,
            InvoiceRepository invoiceRepository,
            AuditLogService auditLogService,
            DiscountEngine discountEngine) {
        this.userRepository = userRepository;
        this.clientRepository = clientRepository;
        this.pricingItemRepository = pricingItemRepository;
        this.discountRepository = discountRepository;
        this.taxRepository = taxRepository;
        this.invoiceRepository = invoiceRepository;
        this.auditLogService = auditLogService;
        this.discountEngine = discountEngine;
    }

    @Transactional(readOnly = true)
    public List<PricingItemDto> listItems(String email) {
        Long organizationId = getActor(email).getOrganization().getId();
        return pricingItemRepository.findAllByOrganizationIdOrderByNameAsc(organizationId)
                .stream().map(PricingItemDto::from).toList();
    }

    @Transactional
    public PricingItemDto createItem(String email, PricingItemDto request, String ipAddress) {
        User actor = getActor(email);
        PricingItem item = PricingItem.create(
                actor.getOrganization(), request.name().trim(), normalize(request.description()),
                request.basePrice(), normalize(request.unit()));
        if (request.active() != null) {
            item.setActive(request.active());
        }
        PricingItem saved = pricingItemRepository.save(item);
        auditLogService.record(
                "PRICING_ITEM_CREATED", actor, "PricingItem", saved.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return PricingItemDto.from(saved);
    }

    @Transactional
    public PricingItemDto updateItem(String email, Long id, PricingItemDto request, String ipAddress) {
        User actor = getActor(email);
        PricingItem item = pricingItemRepository.findByIdAndOrganizationId(id, actor.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Pricing item", "id", id));
        item.setName(request.name().trim());
        item.setDescription(normalize(request.description()));
        item.setBasePrice(request.basePrice());
        item.setUnit(normalize(request.unit()));
        if (request.active() != null) {
            item.setActive(request.active());
        }
        auditLogService.record(
                "PRICING_ITEM_UPDATED", actor, "PricingItem", id.toString(),
                ipAddress, null, null, "SUCCESS");
        return PricingItemDto.from(item);
    }

    @Transactional
    public void deleteItem(String email, Long id, String ipAddress) {
        User actor = getActor(email);
        PricingItem item = pricingItemRepository.findByIdAndOrganizationId(id, actor.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Pricing item", "id", id));
        item.setActive(false);
        auditLogService.record(
                "PRICING_ITEM_ARCHIVED", actor, "PricingItem", id.toString(),
                ipAddress, null, null, "SUCCESS");
    }

    @Transactional(readOnly = true)
    public List<DiscountDto> listDiscounts(String email) {
        Long organizationId = getActor(email).getOrganization().getId();
        return discountRepository.findAllByOrganizationIdOrderByNameAsc(organizationId)
                .stream().map(DiscountDto::from).toList();
    }

    @Transactional
    public DiscountDto createDiscount(String email, DiscountDto request, String ipAddress) {
        User actor = getActor(email);
        validateDiscount(request);
        Discount discount = Discount.create(
                actor.getOrganization(), request.name().trim(), request.type(), request.value(),
                request.minAmount(), request.minQuantity(), request.validFrom(), request.validTo());
        if (request.active() != null) {
            discount.setActive(request.active());
        }
        Discount saved = discountRepository.save(discount);
        auditLogService.record(
                "DISCOUNT_CREATED", actor, "Discount", saved.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return DiscountDto.from(saved);
    }

    @Transactional
    public DiscountDto updateDiscount(String email, Long id, DiscountDto request, String ipAddress) {
        User actor = getActor(email);
        validateDiscount(request);
        Discount discount = discountRepository.findByIdAndOrganizationId(id, actor.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Discount", "id", id));
        discount.setName(request.name().trim());
        discount.setType(request.type());
        discount.setValue(request.value());
        discount.setMinAmount(request.minAmount());
        discount.setMinQuantity(request.minQuantity());
        discount.setValidFrom(request.validFrom());
        discount.setValidTo(request.validTo());
        if (request.active() != null) {
            discount.setActive(request.active());
        }
        auditLogService.record(
                "DISCOUNT_UPDATED", actor, "Discount", id.toString(),
                ipAddress, null, null, "SUCCESS");
        return DiscountDto.from(discount);
    }

    @Transactional
    public void deleteDiscount(String email, Long id, String ipAddress) {
        User actor = getActor(email);
        Discount discount = discountRepository.findByIdAndOrganizationId(id, actor.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Discount", "id", id));
        discount.setActive(false);
        auditLogService.record(
                "DISCOUNT_ARCHIVED", actor, "Discount", id.toString(),
                ipAddress, null, null, "SUCCESS");
    }

    @Transactional(readOnly = true)
    public List<TaxDto> listTaxes(String email) {
        Long organizationId = getActor(email).getOrganization().getId();
        return taxRepository.findAllByOrganizationIdOrderByNameAsc(organizationId)
                .stream().map(TaxDto::from).toList();
    }

    @Transactional
    public TaxDto createTax(String email, TaxDto request, String ipAddress) {
        User actor = getActor(email);
        Tax tax = Tax.create(
                actor.getOrganization(), request.name().trim(), request.rate(),
                Boolean.TRUE.equals(request.isDefault()));
        Tax saved = taxRepository.save(tax);
        if (saved.isDefault()) {
            unsetOtherDefaultTaxes(actor.getOrganization().getId(), saved.getId());
        }
        auditLogService.record(
                "TAX_CREATED", actor, "Tax", saved.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return TaxDto.from(saved);
    }

    @Transactional
    public TaxDto updateTax(String email, Long id, TaxDto request, String ipAddress) {
        User actor = getActor(email);
        Tax tax = taxRepository.findByIdAndOrganizationId(id, actor.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Tax", "id", id));
        tax.setName(request.name().trim());
        tax.setRate(request.rate());
        tax.setDefault(Boolean.TRUE.equals(request.isDefault()));
        if (tax.isDefault()) {
            unsetOtherDefaultTaxes(actor.getOrganization().getId(), tax.getId());
        }
        auditLogService.record(
                "TAX_UPDATED", actor, "Tax", id.toString(),
                ipAddress, null, null, "SUCCESS");
        return TaxDto.from(tax);
    }

    @Transactional
    public void deleteTax(String email, Long id, String ipAddress) {
        User actor = getActor(email);
        Tax tax = taxRepository.findByIdAndOrganizationId(id, actor.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Tax", "id", id));
        taxRepository.delete(tax);
        auditLogService.record(
                "TAX_DELETED", actor, "Tax", id.toString(),
                ipAddress, null, null, "SUCCESS");
    }

    @Transactional(readOnly = true)
    public PricingRecommendationResponse recommend(String email, Long clientId) {
        User actor = getActor(email);
        Long organizationId = actor.getOrganization().getId();
        Client client = clientRepository.findByIdAndOrganizationId(clientId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Client", "id", clientId));
        List<Invoice> history = invoiceRepository.findAllByOrganizationIdAndClientIdAndStatusInOrderByIssueDateDesc(
                organizationId,
                clientId,
                List.copyOf(EnumSet.of(
                        Invoice.InvoiceStatus.SENT,
                        Invoice.InvoiceStatus.PARTIALLY_PAID,
                        Invoice.InvoiceStatus.PAID,
                        Invoice.InvoiceStatus.OVERDUE)));
        BigDecimal lifetimeBilled = history.stream()
                .map(Invoice::getGrandTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        int unitsOrdered = 0;
        Map<Long, Integer> itemUnits = new HashMap<>();
        for (Invoice invoice : history) {
            for (InvoiceItem line : invoice.getItems()) {
                unitsOrdered += line.getQuantity();
                if (line.getPricingItem() != null) {
                    itemUnits.merge(line.getPricingItem().getId(), line.getQuantity(), Integer::sum);
                }
            }
        }
        BigDecimal sampleSubtotal = lifetimeBilled.signum() > 0
                ? lifetimeBilled.divide(BigDecimal.valueOf(history.size()), 2, RoundingMode.HALF_UP)
                : new BigDecimal("100.00");
        DiscountEngine.BestDiscount bestDiscount = discountEngine.recommendBest(
                discountRepository.findAllByOrganizationIdAndIsActiveTrueOrderByNameAsc(organizationId),
                sampleSubtotal, unitsOrdered, LocalDate.now(), true);
        List<PricingItem> catalog = pricingItemRepository.findAllByOrganizationIdAndIsActiveTrueOrderByNameAsc(organizationId);
        List<PricingRecommendationResponse.ItemRecommendation> recommendations = catalog.stream()
                .map(item -> {
                    int pastUnits = itemUnits.getOrDefault(item.getId(), 0);
                    BigDecimal recommendedPrice = pastUnits >= 3
                            ? item.getBasePrice().multiply(new BigDecimal("0.95")).setScale(2, RoundingMode.HALF_UP)
                            : item.getBasePrice();
                    String reason = pastUnits >= 3
                            ? "Frequently ordered; loyalty pricing includes 5% off."
                            : pastUnits > 0
                                    ? "Previously purchased by this client."
                                    : "Available in the organization catalog.";
                    return new PricingRecommendationResponse.ItemRecommendation(
                            item.getId(), item.getName(), item.getBasePrice(), recommendedPrice, pastUnits, reason);
                })
                .sorted(Comparator.comparingInt(
                        (PricingRecommendationResponse.ItemRecommendation item) -> item.priorUnits()).reversed())
                .limit(5)
                .toList();
        return new PricingRecommendationResponse(
                client.getId(), history.size(), lifetimeBilled,
                bestDiscount.discount() == null ? null : DiscountDto.from(bestDiscount.discount()),
                bestDiscount.amount(), recommendations);
    }

    private void unsetOtherDefaultTaxes(Long organizationId, Long retainedTaxId) {
        taxRepository.findAllByOrganizationIdOrderByNameAsc(organizationId).stream()
                .filter(Tax::isDefault)
                .filter(tax -> !tax.getId().equals(retainedTaxId))
                .forEach(tax -> tax.setDefault(false));
    }

    private void validateDiscount(DiscountDto request) {
        if (request.type() == Discount.DiscountType.QUANTITY
                && (request.minQuantity() == null || request.minQuantity() <= 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity discounts require a positive minimum quantity");
        }
        if (request.type() != Discount.DiscountType.FLAT
                && request.value().compareTo(new BigDecimal("100")) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Percentage discounts cannot exceed 100%");
        }
        if (request.validFrom() != null && request.validTo() != null
                && request.validFrom().isAfter(request.validTo())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Discount start date must be before its end date");
        }
    }

    private User getActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
