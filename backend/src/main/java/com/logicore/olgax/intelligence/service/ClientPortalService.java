package com.logicore.olgax.intelligence.service;

import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.billing.service.InvoicePdfService;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.intelligence.dto.PortalDashboardResponse;
import com.logicore.olgax.intelligence.dto.PortalInvoiceDto;
import com.logicore.olgax.intelligence.dto.PortalPaymentDto;
import com.logicore.olgax.payment.dto.GatewayCheckoutRequest;
import com.logicore.olgax.payment.dto.GatewayCheckoutResponse;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.repository.PaymentRepository;
import com.logicore.olgax.payment.service.PaymentService;
import com.logicore.olgax.payment.service.PaymentReceiptPdf;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Objects;

/**
 * Provides the client portal service service for the Intelligence module.
 *
 * @author Olgax development team
 */
@Service
public class ClientPortalService {

    private final UserRepository userRepository;
    private final ClientRepository clientRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final InvoicePdfService invoicePdfService;
    private final PaymentService paymentService;

/**
 * Executes the client portal service operation for this service.
 * @param userRepository input supplied for the operation
 * @param clientRepository input supplied for the operation
 * @param invoiceRepository input supplied for the operation
 * @param paymentRepository input supplied for the operation
 * @param invoicePdfService input supplied for the operation
 * @param paymentService input supplied for the operation
 */
    public ClientPortalService(
            UserRepository userRepository,
            ClientRepository clientRepository,
            InvoiceRepository invoiceRepository,
            PaymentRepository paymentRepository,
            InvoicePdfService invoicePdfService,
            PaymentService paymentService) {
        this.userRepository = userRepository;
        this.clientRepository = clientRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.invoicePdfService = invoicePdfService;
        this.paymentService = paymentService;
    }

/**
 * Executes the dashboard operation for this service.
 * @param email input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public PortalDashboardResponse dashboard(String email) {
        Client client = resolveClient(email);
        List<Invoice> invoices = ownInvoices(client);
        List<Payment> payments = ownPayments(client);

        BigDecimal totalInvoiced = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        BigDecimal outstanding = BigDecimal.ZERO;
        var balances = new LinkedHashMap<String, PortalDashboardResponse.CurrencyBalance>();
        List<PortalInvoiceDto> portalInvoices = invoices.stream()
                .map(invoice -> new PortalInvoiceDto(
                        invoice.getId(),
                        invoice.getInvoiceNumber(),
                        invoice.getIssueDate(),
                        invoice.getDueDate(),
                        invoice.getStatus(),
                        invoice.getGrandTotal(),
                        invoice.getAmountPaid(),
                        amountDue(invoice), invoice.documentDetails().getIssuedCurrency()))
                .toList();
        for (Invoice invoice : invoices) {
            if (invoice.getStatus() == Invoice.InvoiceStatus.DRAFT
                    || invoice.getStatus() == Invoice.InvoiceStatus.CANCELLED) {
                continue;
            }
            String currency = invoice.documentDetails().getIssuedCurrency();
            var entry = new PortalDashboardResponse.CurrencyBalance(currency, invoice.getGrandTotal(),
                    invoice.getAmountPaid(), invoice.outstanding());
            balances.merge(currency, entry, (first, second) -> new PortalDashboardResponse.CurrencyBalance(
                    currency, first.invoiced().add(second.invoiced()), first.paid().add(second.paid()),
                    first.outstanding().add(second.outstanding())));
            if (Objects.equals(currency, client.getOrganization().getCurrency())) {
                totalInvoiced = totalInvoiced.add(invoice.getGrandTotal());
                totalPaid = totalPaid.add(invoice.getAmountPaid());
                outstanding = outstanding.add(invoice.outstanding());
            }
        }
        List<PortalPaymentDto> portalPayments = payments.stream()
                .map(payment -> new PortalPaymentDto(
                        payment.getId(),
                        payment.getInvoice().getId(),
                        payment.getInvoice().getInvoiceNumber(),
                        payment.getAmount(),
                        payment.getPaymentDate(),
                        payment.getPaymentMethod(),
                        payment.getStatus(), payment.getInvoice().documentDetails().getIssuedCurrency()))
                .toList();
        return new PortalDashboardResponse(
                client.getName(), totalInvoiced, totalPaid, outstanding, portalInvoices, portalPayments,
                paymentService.isDemoCheckoutEnabled(), List.copyOf(balances.values()));
    }

/**
 * Executes the invoice pdf operation for this service.
 * @param email input supplied for the operation
 * @param invoiceId input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public byte[] invoicePdf(String email, Long invoiceId) {
        Client client = resolveClient(email);
        Invoice invoice = getClientInvoice(client, invoiceId);
        return invoicePdfService.generate(invoice);
    }

/**
 * Executes the receipt operation for this service.
 * @param identity input supplied for the operation
 * @param id input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public byte[] receipt(String identity, Long id) {
        Client client = resolveClient(identity);
        Payment payment = paymentRepository.findByIdAndOrganizationId(id, client.getOrganization().getId())
                .filter(entry -> entry.getInvoice() != null)
                .filter(entry -> client.getId().equals(entry.getInvoice().getClient().getId()))
                .filter(entry -> entry.getInvoice().isVisibleInPortal())
                .filter(PaymentReceiptPdf::isConfirmed)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", "id", id));
        return PaymentReceiptPdf.generate(payment);
    }

/**
 * Executes the checkout operation for this service.
 * @param email input supplied for the operation
 * @param invoiceId input supplied for the operation
 * @param provider input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public GatewayCheckoutResponse checkout(
            String email, Long invoiceId, GatewayCheckoutRequest.Provider provider) {
        Client client = resolveClient(email);
        Invoice invoice = getClientInvoice(client, invoiceId);
        if (invoice.getStatus() != Invoice.InvoiceStatus.SENT
                && invoice.getStatus() != Invoice.InvoiceStatus.PARTIALLY_PAID
                && invoice.getStatus() != Invoice.InvoiceStatus.OVERDUE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Only sent or outstanding invoices can be paid online");
        }
        return paymentService.checkout(email, new GatewayCheckoutRequest(invoiceId, provider));
    }

/**
 * Executes the resolve client operation for this service.
 * @param email input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public Client resolveClient(String email) {
        User actor = getActor(email);
        if (actor.getRole() != RoleType.CLIENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Client portal access is required");
        }
        return clientRepository.findByPortalUserIdAndOrganizationId(
                        actor.getId(), actor.getOrganization().getId())
                .filter(Client::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Client portal profile", "userId", actor.getId()));
    }

/**
 * Executes the own invoices operation for this service.
 * @param client input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public List<Invoice> ownInvoices(Client client) {
        return invoiceRepository.findAllByOrganizationIdAndClientIdOrderByIssueDateDesc(
                client.getOrganization().getId(), client.getId()).stream()
                .filter(Invoice::isVisibleInPortal)
                .toList();
    }

/**
 * Executes the own payments operation for this service.
 * @param client input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public List<Payment> ownPayments(Client client) {
        return paymentRepository.findAllByOrganizationIdAndInvoiceClientIdOrderByPaymentDateDesc(
                client.getOrganization().getId(), client.getId()).stream()
                .filter(payment -> payment.getInvoice().isVisibleInPortal())
                .filter(PaymentReceiptPdf::isConfirmed)
                .toList();
    }

    private Invoice getClientInvoice(Client client, Long invoiceId) {
        return invoiceRepository.findByIdAndOrganizationIdAndClientId(
                        invoiceId, client.getOrganization().getId(), client.getId())
                .filter(Invoice::isVisibleInPortal)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", invoiceId));
    }

    private BigDecimal amountDue(Invoice invoice) {
        return invoice.getGrandTotal().subtract(invoice.getAmountPaid()).max(BigDecimal.ZERO);
    }

    private User getActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }
}
