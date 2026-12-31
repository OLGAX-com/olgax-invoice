package com.logicore.olgax.intelligence.service;

import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.entity.Quotation;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.billing.repository.QuotationRepository;
import com.logicore.olgax.billing.service.InvoicePdfService;
import com.logicore.olgax.common.security.BranchScope;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.intelligence.dto.PortalDashboardResponse;
import com.logicore.olgax.intelligence.dto.PortalInvoiceDto;
import com.logicore.olgax.intelligence.dto.PortalPaymentDto;
import com.logicore.olgax.intelligence.dto.PortalQuotationDto;
import com.logicore.olgax.intelligence.dto.NotificationAlertDto;
import com.logicore.olgax.intelligence.repository.NotificationAlertRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import jakarta.persistence.EntityManager;
import org.hibernate.Session;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.logicore.olgax.payment.dto.GatewayCheckoutRequest;
import com.logicore.olgax.payment.dto.GatewayCheckoutResponse;
import com.logicore.olgax.payment.dto.PaymentResponse;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.repository.PaymentRepository;
import com.logicore.olgax.payment.service.PaymentService;
import com.logicore.olgax.payment.service.PaymentReceiptPdf;

import java.math.BigDecimal;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Set;
import java.util.LinkedHashSet;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.function.Supplier;

/**
 * Provides the client portal service service for the Intelligence module.
 *
 * @author Olgax development team
 */
@Service
public class ClientPortalService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ClientPortalService.class);

    private final UserRepository userRepository;
    private final ClientRepository clientRepository;
    private final InvoiceRepository invoiceRepository;
    private final QuotationRepository quotationRepository;
    private final PaymentRepository paymentRepository;
    private final InvoicePdfService invoicePdfService;
    private final PaymentService paymentService;
    private final NotificationAlertRepository notificationAlertRepository;
    private final NotificationService notificationService;
    private final EntityManager entityManager;

/**
 * Executes the client portal service operation for this service.
 * @param userRepository input supplied for the operation
 * @param clientRepository input supplied for the operation
 * @param invoiceRepository input supplied for the operation
 * @param paymentRepository input supplied for the operation
 * @param invoicePdfService input supplied for the operation
 * @param paymentService input supplied for the operation
 */
    @Autowired
    public ClientPortalService(
            UserRepository userRepository,
            ClientRepository clientRepository,
            InvoiceRepository invoiceRepository,
            QuotationRepository quotationRepository,
            PaymentRepository paymentRepository,
            InvoicePdfService invoicePdfService,
            PaymentService paymentService,
            NotificationAlertRepository notificationAlertRepository,
            NotificationService notificationService,
            EntityManager entityManager) {
        this.userRepository = userRepository;
        this.clientRepository = clientRepository;
        this.invoiceRepository = invoiceRepository;
        this.quotationRepository = quotationRepository;
        this.paymentRepository = paymentRepository;
        this.invoicePdfService = invoicePdfService;
        this.paymentService = paymentService;
        this.notificationAlertRepository = notificationAlertRepository;
        this.notificationService = notificationService;
        this.entityManager = entityManager;
    }

    public ClientPortalService(
            UserRepository userRepository,
            ClientRepository clientRepository,
            InvoiceRepository invoiceRepository,
            QuotationRepository quotationRepository,
            PaymentRepository paymentRepository,
            InvoicePdfService invoicePdfService,
            PaymentService paymentService,
            NotificationAlertRepository notificationAlertRepository,
            NotificationService notificationService) {
        this(userRepository, clientRepository, invoiceRepository, quotationRepository,
                paymentRepository, invoicePdfService, paymentService, notificationAlertRepository,
                notificationService, null);
    }

    public ClientPortalService(
            UserRepository userRepository,
            ClientRepository clientRepository,
            InvoiceRepository invoiceRepository,
            QuotationRepository quotationRepository,
            PaymentRepository paymentRepository,
            InvoicePdfService invoicePdfService,
            PaymentService paymentService,
            NotificationAlertRepository notificationAlertRepository) {
        this(userRepository, clientRepository, invoiceRepository, quotationRepository,
                paymentRepository, invoicePdfService, paymentService, notificationAlertRepository, null);
    }

    public ClientPortalService(
            UserRepository userRepository,
            ClientRepository clientRepository,
            InvoiceRepository invoiceRepository,
            PaymentRepository paymentRepository,
            InvoicePdfService invoicePdfService,
            PaymentService paymentService) {
        this(userRepository, clientRepository, invoiceRepository, null,
            paymentRepository, invoicePdfService, paymentService, null);
    }

/**
 * Executes the dashboard operation for this service.
 * @param email input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public PortalDashboardResponse dashboard(String email) {
        return getPortalDashboard(email);
    }

    @Transactional
    public PortalDashboardResponse getPortalDashboard(String authenticatedName) {
        User actor = resolvePortalUser(authenticatedName);
        List<Client> clients = resolveClients(actor);
        Client primaryClient = clients.get(0);
        Set<Long> clientIds = clients.stream().map(Client::getId)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        List<Invoice> invoices = findPortalInvoices(clientIds).stream()
                .filter(invoice -> invoice.getStatus() != Invoice.InvoiceStatus.DRAFT)
                .toList();
        LOGGER.info("[PORTAL DEBUG] authName={}, resolvedUserEmail={}, userId={}, matchedClientIds={}, totalInvoicesFound={}",
                authenticatedName, actor.getEmail(), actor.getId(), clientIds, invoices.size());
        List<Payment> payments = ownPayments(clients);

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
            if (Objects.equals(currency, primaryClient.getOrganization().getCurrency())) {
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
                actor.getFullName() == null || actor.getFullName().isBlank()
                        ? primaryClient.getName() : actor.getFullName(),
                totalInvoiced, totalPaid, outstanding, portalInvoices, portalPayments,
                paymentService.isDemoCheckoutEnabled(), List.copyOf(balances.values()),
                ownQuotations(clients),
                ownNotifications(actor, clients));
    }

    private List<NotificationAlertDto> ownNotifications(User actor, List<Client> clients) {
        if (notificationAlertRepository == null) return List.of();
        Set<Long> clientIds = clients.stream().map(Client::getId).collect(java.util.stream.Collectors.toSet());
        return withoutBranchFilter(() -> notificationAlertRepository.findClientPortalAlerts(
                        actor.getId(), clientIds.isEmpty() ? Set.of(-1L) : clientIds)
                .stream()
                .filter(com.logicore.olgax.intelligence.entity.NotificationAlert::isVisibleToClient)
                .map(NotificationAlertDto::from)
                .toList());
    }

    @Transactional
    public PortalQuotationDto decideQuotation(String email, Long quotationId, boolean accepted) {
        User actor = getActor(email);
        Set<Long> clientIds = resolveClientIds(actor);
        Quotation quotation = withoutBranchFilter(() -> quotationRepository.findById(quotationId))
                .orElseThrow(() -> new ResourceNotFoundException("Quotation", "id", quotationId));
        if (!clientIds.contains(quotation.getClient().getId())) {
            throw new ResourceNotFoundException("Quotation", "id", quotationId);
        }
        if (quotation.getStatus() != Quotation.QuotationStatus.SENT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only sent quotations can be accepted or rejected");
        }
        quotation.setStatus(accepted ? Quotation.QuotationStatus.ACCEPTED : Quotation.QuotationStatus.REJECTED);
        if (accepted) {
            quotation.setAcceptedAt(LocalDateTime.now(ZoneOffset.UTC));
            quotation.setAcceptedByUserId(actor.getId());
            quotation.setAcceptanceEvidence("Accepted by client portal");
        } else {
            quotation.setAcceptanceEvidence("Rejected by client portal");
        }
        if (notificationService != null) {
            notificationService.createAdminNotification(
                    quotation.getOrganization(), quotation.getClient(),
                    accepted ? "Quotation accepted" : "Quotation rejected",
                    quotation.getClient().getName() + " "
                            + (accepted ? "accepted" : "rejected") + " quotation "
                            + quotation.getQuotationNumber());
        }
        return portalQuotation(quotation);
    }

    private List<PortalQuotationDto> ownQuotations(List<Client> clients) {
        if (quotationRepository == null) return List.of();
        Set<Long> clientIds = clients.stream().map(Client::getId).collect(java.util.stream.Collectors.toSet());
        if (clientIds.isEmpty()) return List.of();
        return withoutBranchFilter(() -> quotationRepository.findAllByClientIdInAndStatusInOrderByIssueDateDesc(
                        clientIds, List.of(Quotation.QuotationStatus.SENT,
                                Quotation.QuotationStatus.ACCEPTED, Quotation.QuotationStatus.REJECTED)))
                .stream().map(this::portalQuotation).toList();
    }

    private PortalQuotationDto portalQuotation(Quotation quotation) {
        return new PortalQuotationDto(
                quotation.getId(), quotation.getQuotationNumber(), quotation.getIssueDate(),
                quotation.getValidUntil(), quotation.getStatus(), quotation.getGrandTotal(),
                quotation.getCurrency(), quotation.getAcceptedAt(), quotation.getAcceptanceEvidence());
    }

/**
 * Executes the invoice pdf operation for this service.
 * @param email input supplied for the operation
 * @param invoiceId input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public byte[] invoicePdf(String email, Long invoiceId) {
        User actor = getActor(email);
        Invoice invoice = getClientInvoice(actor, invoiceId);
        return invoicePdfService.generate(invoice);
    }

    @Transactional(readOnly = true)
    public PortalInvoicePdf invoicePdfDocument(String email, Long invoiceId) {
        User actor = getActor(email);
        Invoice invoice = getClientInvoice(actor, invoiceId);
        return new PortalInvoicePdf(invoice.getInvoiceNumber(), invoicePdfService.generate(invoice));
    }

    public record PortalInvoicePdf(String invoiceNumber, byte[] content) {
    }

    @Transactional
    public NotificationAlertDto markNotificationRead(String email, Long notificationId) {
        return notificationService.markRead(email, notificationId);
    }

    @Transactional
    public int markAllNotificationsRead(String email) {
        return notificationService.markAllPortalRead(email);
    }

/**
 * Executes the receipt operation for this service.
 * @param identity input supplied for the operation
 * @param id input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public byte[] receipt(String identity, Long id) {
        User actor = getActor(identity);
        Set<Long> clientIds = resolveClientIds(actor);
        Payment payment = paymentRepository.findById(id)
                .filter(entry -> entry.getInvoice() != null)
                .filter(entry -> clientIds.contains(entry.getInvoice().getClient().getId()))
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
        Invoice invoice = getClientInvoice(getActor(email), invoiceId);
        if (invoice.getStatus() != Invoice.InvoiceStatus.SENT
                && invoice.getStatus() != Invoice.InvoiceStatus.PARTIALLY_PAID
                && invoice.getStatus() != Invoice.InvoiceStatus.OVERDUE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Only sent or outstanding invoices can be paid online");
        }
        return paymentService.checkout(email, new GatewayCheckoutRequest(invoiceId, provider));
    }

    @Transactional
    public PaymentResponse payInvoice(
            String email, Long invoiceId, BigDecimal amount, Payment.PaymentMethod paymentMethod) {
        User actor = getActor(email);
        Invoice invoice = getClientInvoice(actor, invoiceId);
        return paymentService.payFromPortal(invoice, amount, paymentMethod);
    }

/**
 * Executes the resolve client operation for this service.
 * @param email input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public List<Client> resolveClients(String email) {
        User actor = getActor(email);
        return resolveClients(actor);
    }

    @Transactional
    public List<Client> resolveClients(User actor) {
        if (actor.getRole() != RoleType.CLIENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Client portal access is required");
        }
        var resolved = new LinkedHashMap<Long, Client>();
        withoutBranchFilter(() -> clientRepository.findAllByPortalUserId(actor.getId()))
                .forEach(client -> resolved.put(client.getId(), client));
        var emailMatches = withoutBranchFilter(
                () -> clientRepository.findAllByEmailIgnoreCase(actor.getEmail().trim()));
        var toSave = new java.util.ArrayList<Client>();
        for (Client client : emailMatches) {
            if (client.getPortalUser() == null) {
                client.setPortalUser(actor);
                toSave.add(client);
            }
            resolved.putIfAbsent(client.getId(), client);
        }
        if (!toSave.isEmpty()) clientRepository.saveAll(toSave);
        if (resolved.isEmpty()) {
            throw new ResourceNotFoundException("Client portal profile", "userId", actor.getId());
        }
        return List.copyOf(resolved.values());
    }

    private List<Invoice> findPortalInvoices(Set<Long> clientIds) {
        return withoutBranchFilter(
                () -> invoiceRepository.findAllByClientIdInOrderByIssueDateDesc(clientIds));
    }

    private <T> T withoutBranchFilter(Supplier<T> operation) {
        if (entityManager == null) return operation.get();
        Session session = entityManager.unwrap(Session.class);
        boolean branchFilterEnabled = session.getEnabledFilter(BranchScope.FILTER) != null;
        if (branchFilterEnabled) session.disableFilter(BranchScope.FILTER);
        try {
            return operation.get();
        } finally {
            if (branchFilterEnabled) session.enableFilter(BranchScope.FILTER);
        }
    }

    @Transactional
    public Client resolveClient(String email) {
        return resolveClients(email).get(0);
    }

/**
 * Executes the own invoices operation for this service.
 * @param client input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public List<Invoice> ownInvoices(Client client) {
        User actor = client.getPortalUser();
        if (actor == null) return List.of();
        Set<Long> clientIds = resolveClientIds(actor);
        return invoiceRepository.findAllByClientIdInOrderByIssueDateDesc(clientIds).stream()
                .filter(invoice -> invoice.getStatus() != Invoice.InvoiceStatus.DRAFT)
                .toList();
    }

/**
 * Executes the own payments operation for this service.
 * @param client input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public List<Payment> ownPayments(Client client) {
        return ownPayments(resolveClients(client.getPortalUser()));
    }

    private List<Payment> ownPayments(List<Client> clients) {
        var payments = new LinkedHashMap<Long, Payment>();
        for (Client matched : clients) {
            withoutBranchFilter(() -> paymentRepository
                            .findAllByOrganizationIdAndInvoiceClientIdOrderByPaymentDateDesc(
                                    matched.getOrganization().getId(), matched.getId())).stream()
                    .forEach(payment -> payments.put(payment.getId(), payment));
        }
        return payments.values().stream()
                .sorted((first, second) -> second.getPaymentDate().compareTo(first.getPaymentDate()))
                .toList();
    }

    private Set<Long> resolveClientIds(User actor) {
        if (actor == null) return Set.of();
        var ids = new LinkedHashSet<Long>();
        resolveClients(actor).forEach(client -> ids.add(client.getId()));
        return ids;
    }

    private Invoice getClientInvoice(User actor, Long invoiceId) {
        Set<Long> clientIds = resolveClientIds(actor);
        return withoutBranchFilter(() -> invoiceRepository.findByIdAndClientIdIn(invoiceId, clientIds))
                .filter(Invoice::isVisibleInPortal)
                .filter(invoice -> invoice.getStatus() != Invoice.InvoiceStatus.DRAFT)
                .filter(invoice -> invoice.getStatus() != Invoice.InvoiceStatus.CANCELLED)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", invoiceId));
    }

    private BigDecimal amountDue(Invoice invoice) {
        return invoice.getGrandTotal().subtract(invoice.getAmountPaid()).max(BigDecimal.ZERO);
    }

    private User getActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private User resolvePortalUser(String fallbackIdentity) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof User user) {
            return user;
        }
        String identity = authentication == null || authentication.getName() == null
                || authentication.getName().isBlank()
                ? fallbackIdentity : authentication.getName();
        if (identity == null || identity.isBlank()) {
            throw new ResourceNotFoundException("User", "identity", identity);
        }
        return getActor(identity.trim());
    }
}
