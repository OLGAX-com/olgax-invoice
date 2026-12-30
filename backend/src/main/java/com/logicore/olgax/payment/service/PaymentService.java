package com.logicore.olgax.payment.service;

import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.intelligence.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import com.logicore.olgax.auth.service.AuditLogService;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.payment.dto.GatewayCheckoutRequest;
import com.logicore.olgax.payment.dto.GatewayCheckoutResponse;
import com.logicore.olgax.payment.dto.PaymentAnomalyResolutionRequest;
import com.logicore.olgax.payment.dto.PaymentResponse;
import com.logicore.olgax.payment.dto.RecordPaymentRequest;
import com.logicore.olgax.payment.dto.RefundRequest;
import com.logicore.olgax.payment.dto.WebhookPayload;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.repository.PaymentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Provides the payment service service for the Payment module.
 *
 * @author Olgax development team
 */
@Service
public class PaymentService {

    private final UserRepository userRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentAnomalyService anomalyService;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;
    private final boolean demoCheckoutEnabled;
    private final ConcurrentHashMap<String, DemoCheckout> demoCheckouts = new ConcurrentHashMap<>();

/**
 * Executes the payment service operation for this service.
 */
    @Autowired
    public PaymentService(
            UserRepository userRepository,
            InvoiceRepository invoiceRepository,
            PaymentRepository paymentRepository,
            PaymentAnomalyService anomalyService,
            AuditLogService auditLogService,
            NotificationService notificationService,
            @Value("${app.payment.demo-checkout-enabled:false}") boolean demoCheckoutEnabled) {
        this.userRepository = userRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.anomalyService = anomalyService;
        this.auditLogService = auditLogService;
        this.notificationService = notificationService;
        this.demoCheckoutEnabled = demoCheckoutEnabled;
    }

    public PaymentService(
            UserRepository userRepository,
            InvoiceRepository invoiceRepository,
            PaymentRepository paymentRepository,
            PaymentAnomalyService anomalyService,
            AuditLogService auditLogService,
            boolean demoCheckoutEnabled) {
        this(userRepository, invoiceRepository, paymentRepository, anomalyService,
                auditLogService, null, demoCheckoutEnabled);
    }

/**
 * Executes the list operation for this service.
 * @param email input supplied for the operation
 * @param invoiceId input supplied for the operation
 * @param status input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public List<PaymentResponse> list(String email, Long invoiceId, Payment.PaymentStatus status) {
        Long organizationId = getActor(email).getOrganization().getId();
        List<Payment> payments;
        if (invoiceId != null) {
            payments = paymentRepository.findAllByOrganizationIdAndInvoiceIdOrderByPaymentDateDesc(
                    organizationId, invoiceId);
            if (status != null) {
                payments = payments.stream().filter(payment -> payment.getStatus() == status).toList();
            }
        } else if (status != null) {
            payments = paymentRepository.findAllByOrganizationIdAndStatusOrderByPaymentDateDesc(
                    organizationId, status);
        } else {
            payments = paymentRepository.findAllByOrganizationIdOrderByPaymentDateDesc(organizationId);
        }
        return payments.stream().map(PaymentResponse::from).toList();
    }

/**
 * Executes the anomalies operation for this service.
 * @param email input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public List<PaymentResponse> anomalies(String email) {
        Long organizationId = getActor(email).getOrganization().getId();
        return paymentRepository.findAllByOrganizationIdAndIsAnomalyTrueAndStatusOrderByPaymentDateDesc(
                        organizationId, Payment.PaymentStatus.PENDING)
                .stream().map(PaymentResponse::from).toList();
    }

/**
 * Executes the record operation for this service.
 * @param email input supplied for the operation
 * @param request input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public PaymentResponse record(String email, RecordPaymentRequest request, String ipAddress) {
        User actor = getActor(email);
        Invoice invoice = getInvoiceForUpdate(actor, request.invoiceId());
        String key = normalize(request.requestKey());
        if (key != null) {
            Payment recorded = paymentRepository.findByOrganizationIdAndInvoiceIdAndRequestKey(
                    actor.getOrganization().getId(), invoice.getId(), key).orElse(null);
            if (recorded != null) {
                validateRetry(recorded, request);
                return PaymentResponse.from(recorded);
            }
        }
        requirePayable(invoice);
        requireOffline(request.paymentMethod());
        Payment payment = Payment.create(
                actor.getOrganization(), invoice, request.amount(), request.paymentMethod());
        payment.setBranchId(invoice.getBranchId());
        payment.setGatewayReference(normalize(request.gatewayReference()));
        payment.setNotes(normalize(request.notes()));
        payment.setRequestKey(key);
        if (request.paymentDate() != null) {
            if (request.paymentDate().isBefore(invoice.getIssueDate()) || request.paymentDate().isAfter(LocalDate.now())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment date must be between issue and today");
            }
            payment.setPaymentDate(request.paymentDate().atStartOfDay());
        }
        payment.setStatus(Payment.PaymentStatus.PENDING);

        List<String> reasons = anomalyService.evaluate(payment);
        if (!reasons.isEmpty()) {
            return flagPayment(payment, actor, reasons, ipAddress);
        }
        normalizeGatewayReferenceForDatabase(payment);
        applyPayment(payment, invoice);
        Payment saved = paymentRepository.save(payment);
        auditLogService.record(
                "PAYMENT_RECORDED", actor, "Payment", saved.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        notifyAdminPayment(invoice);
        return PaymentResponse.from(saved);
    }

/**
 * Executes the refund operation for this service.
 * @param email input supplied for the operation
 * @param paymentId input supplied for the operation
 * @param request input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public PaymentResponse refund(String email, Long paymentId, RefundRequest request, String ipAddress) {
        User actor = getActor(email);
        Payment original = paymentRepository.findForUpdateByIdAndOrganizationId(
                        paymentId, actor.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment", "id", paymentId));
        requireOffline(original.getPaymentMethod());
        if (original.getInvoice() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A refund requires a linked invoice");
        }
        Invoice invoice = getInvoiceForUpdate(actor, original.getInvoice().getId());
        String key = normalize(request.requestKey());
        if (key != null) {
            Payment recorded = paymentRepository.findByOrganizationIdAndInvoiceIdAndRequestKey(
                    actor.getOrganization().getId(), invoice.getId(), key).orElse(null);
            if (recorded != null) {
                if (recorded.getOriginalPayment() == null || !paymentId.equals(recorded.getOriginalPayment().getId())
                        || recorded.getAmount().compareTo(request.refundAmount()) != 0
                        || !Objects.equals(recorded.getRefundReason(), request.reason().strip())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Refund request was already used with different details");
                }
                return PaymentResponse.from(recorded);
            }
        }
        if (original.getOriginalPayment() != null
                || original.getStatus() == Payment.PaymentStatus.REFUNDED
                || original.isAnomaly()
                || (original.getStatus() != Payment.PaymentStatus.COMPLETED
                    && original.getStatus() != Payment.PaymentStatus.PARTIAL)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This payment is not eligible for a refund");
        }

        if (invoice.getStatus() == Invoice.InvoiceStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A cancelled invoice cannot be refunded");
        }
        BigDecimal refunded = paymentRepository.sumRefundsByOriginalPayment(
                actor.getOrganization().getId(), original.getId(), Payment.PaymentStatus.REFUNDED);
        BigDecimal refundable = original.getAmount().subtract(refunded).max(BigDecimal.ZERO);
        if (request.refundAmount().compareTo(refundable) > 0
                || request.refundAmount().compareTo(invoice.getAmountPaid()) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Refund amount exceeds the payment's refundable balance");
        }

        Payment refund = Payment.create(
                actor.getOrganization(), invoice, request.refundAmount(), original.getPaymentMethod());
        refund.setBranchId(invoice.getBranchId());
        refund.setOriginalPayment(original);
        refund.setParentPaymentId(original.getId());
        refund.setRequestKey(key);
        refund.setStatus(Payment.PaymentStatus.REFUNDED);
        refund.setRefundReason(request.reason().trim());
        refund.setNotes("Refund of payment " + original.getId());

        invoice.setAmountPaid(invoice.getAmountPaid().subtract(request.refundAmount()));
        if (invoice.getAmountPaid().signum() == 0) {
            invoice.setPaymentProgress(Invoice.PaymentProgress.UNPAID);
            invoice.setStatus(Invoice.InvoiceStatus.SENT);
        } else {
            boolean paid = invoice.getAmountPaid().compareTo(invoice.getGrandTotal()) >= 0;
            invoice.setPaymentProgress(paid ? Invoice.PaymentProgress.PAID : Invoice.PaymentProgress.PARTIALLY_PAID);
            invoice.setStatus(paid ? Invoice.InvoiceStatus.PAID : Invoice.InvoiceStatus.PARTIALLY_PAID);
        }
        if (refunded.add(request.refundAmount()).compareTo(original.getAmount()) >= 0) {
            original.setStatus(Payment.PaymentStatus.REFUNDED);
        }

        Payment saved = paymentRepository.save(refund);
        auditLogService.record(
                "PAYMENT_REFUNDED", actor, "Payment", saved.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        return PaymentResponse.from(saved);
    }

/**
 * Executes the resolve anomaly operation for this service.
 * @param email input supplied for the operation
 * @param paymentId input supplied for the operation
 * @param request input supplied for the operation
 * @param ipAddress input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public PaymentResponse resolveAnomaly(
            String email,
            Long paymentId,
            PaymentAnomalyResolutionRequest request,
            String ipAddress) {
        User actor = getActor(email);
        Payment payment = paymentRepository.findForUpdateByIdAndOrganizationId(
                        paymentId, actor.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment", "id", paymentId));
        if (!payment.isAnomaly() || payment.getStatus() != Payment.PaymentStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This payment anomaly has already been resolved");
        }
        Invoice invoice = getInvoiceForUpdate(actor, payment.getInvoice().getId());
        if (request.decision() == PaymentAnomalyResolutionRequest.Decision.REJECT) {
            payment.setStatus(Payment.PaymentStatus.FAILED);
            payment.setNotes(appendNote(payment.getNotes(), "Rejected: " + normalize(request.notes())));
            Payment rejected = paymentRepository.save(payment);
            auditLogService.record(
                    "PAYMENT_ANOMALY_REJECTED", actor, "Payment", rejected.getId().toString(),
                    ipAddress, null, null, "REJECTED");
            return PaymentResponse.from(rejected);
        }

        if (payment.getAnomalyReason() != null
                && payment.getAnomalyReason().startsWith("Gateway amount mismatch")) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "A gateway amount mismatch cannot be approved; reject and record the correct amount");
        }
        List<String> hardStops = anomalyService.hardStopReasons(payment);
        if (!hardStops.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, String.join("; ", hardStops));
        }
        payment.setAnomaly(false);
        payment.setAnomalyReason(null);
        payment.setNotes(appendNote(payment.getNotes(), "Approved: " + normalize(request.notes())));
        applyPayment(payment, invoice);
        Payment approved = paymentRepository.save(payment);
        auditLogService.record(
                "PAYMENT_ANOMALY_APPROVED", actor, "Payment", approved.getId().toString(),
                ipAddress, null, null, "SUCCESS");
        notifyAdminPayment(invoice);
        return PaymentResponse.from(approved);
    }

/**
 * Executes the is demo checkout enabled operation for this service.
 * @return the operation result
 */
    public boolean isDemoCheckoutEnabled() {
        return demoCheckoutEnabled;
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
        Payment payment = paymentRepository.findByIdAndOrganizationId(id, actor.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment", "id", id));
        return PaymentReceiptPdf.generate(payment);
    }

/**
 * Executes the checkout operation for this service.
 * @param identity input supplied for the operation
 * @param request input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public GatewayCheckoutResponse checkout(String identity, GatewayCheckoutRequest request) {
        if (!demoCheckoutEnabled) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Demo checkout is disabled");
        }
        User actor = getActor(identity);
        Invoice invoice = invoiceRepository.findByIdAndOrganizationId(request.invoiceId(), actor.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", request.invoiceId()));
        requirePayable(invoice);
        String reference = "DEMO-" + UUID.randomUUID();
        demoCheckouts.put(reference, new DemoCheckout(
                actor.getOrganization().getId(), invoice.getId(), invoice.outstanding(),
                request.provider(), Payment.PaymentStatus.PENDING));
        return new GatewayCheckoutResponse(reference, request.provider(),
                invoice.outstanding(), invoice.documentDetails().getIssuedCurrency(), true);
    }

    @Transactional
    public PaymentResponse payFromPortal(Invoice requestedInvoice, GatewayCheckoutRequest.Provider provider) {
        Payment.PaymentMethod method = provider == GatewayCheckoutRequest.Provider.STRIPE
                ? Payment.PaymentMethod.STRIPE : Payment.PaymentMethod.PAYPAL;
        return payFromPortal(requestedInvoice, null, method);
    }

    @Transactional
    public PaymentResponse payFromPortal(
            Invoice requestedInvoice, BigDecimal requestedAmount, Payment.PaymentMethod method) {
        if (!demoCheckoutEnabled) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Demo checkout is disabled");
        }
        Invoice invoice = invoiceRepository.findForPaymentByIdAndOrganizationId(
                        requestedInvoice.getId(), requestedInvoice.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", requestedInvoice.getId()));
        if (!invoice.isVisibleInPortal()) {
            throw new ResourceNotFoundException("Invoice", "id", invoice.getId());
        }
        requirePayable(invoice);

        if (method != Payment.PaymentMethod.STRIPE && method != Payment.PaymentMethod.BANK_TRANSFER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a supported portal payment method");
        }
        BigDecimal amount = requestedAmount == null ? invoice.outstanding() : requestedAmount;
        if (amount.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment amount must be greater than zero");
        }
        if (amount.compareTo(invoice.outstanding()) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Payment exceeds the invoice's remaining balance");
        }
        Payment payment = Payment.create(invoice.getOrganization(), invoice, amount, method);
        payment.setBranchId(invoice.getBranchId());
        payment.setGatewayReference(method == Payment.PaymentMethod.STRIPE
                ? "DEMO-" + UUID.randomUUID() : null);
        payment.setPaymentDate(LocalDateTime.now(ZoneOffset.UTC));
        invoice.setAmountPaid(invoice.getAmountPaid().add(amount));
        boolean paid = invoice.getAmountPaid().compareTo(invoice.getGrandTotal()) >= 0;
        invoice.setPaymentProgress(paid ? Invoice.PaymentProgress.PAID : Invoice.PaymentProgress.PARTIALLY_PAID);
        invoice.setStatus(paid ? Invoice.InvoiceStatus.PAID : Invoice.InvoiceStatus.PARTIALLY_PAID);
        payment.setStatus(paid ? Payment.PaymentStatus.COMPLETED : Payment.PaymentStatus.PARTIAL);

        Payment saved = paymentRepository.save(payment);
        notifyAdminPayment(invoice);
        return PaymentResponse.from(saved);
    }

/**
 * Executes the webhook operation for this service.
 * @param payload input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public PaymentResponse webhook(WebhookPayload payload) {
        if (!demoCheckoutEnabled) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Demo webhook is disabled");
        }
        if (payload.signature() == null || payload.signature().isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Webhook signature is required");
        }
        DemoCheckout checkout = demoCheckouts.get(payload.gatewayReference());
        if (checkout == null || checkout.organizationId() != payload.organizationId()
                || checkout.provider() != payload.provider()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown demo checkout");
        }
        if (checkout.status() == Payment.PaymentStatus.COMPLETED
                || checkout.status() == Payment.PaymentStatus.PARTIAL) {
            Invoice existing = invoiceRepository.findByIdAndOrganizationId(
                    checkout.invoiceId(), payload.organizationId()).orElse(null);
            if (existing == null) throw new ResourceNotFoundException("Invoice", "id", checkout.invoiceId());
            Payment duplicate = demoPayment(existing, checkout, payload.gatewayReference());
            duplicate.setStatus(checkout.status());
            return PaymentResponse.from(duplicate);
        }
        if (payload.status() == WebhookPayload.EventStatus.FAILED) {
            demoCheckouts.put(payload.gatewayReference(),
                    new DemoCheckout(checkout.organizationId(), checkout.invoiceId(), checkout.amount(),
                            checkout.provider(), Payment.PaymentStatus.FAILED));
            Invoice existing = invoiceRepository.findByIdAndOrganizationId(
                    checkout.invoiceId(), payload.organizationId()).orElseThrow();
            Payment failed = demoPayment(existing, checkout, payload.gatewayReference());
            failed.setStatus(Payment.PaymentStatus.FAILED);
            return PaymentResponse.from(failed);
        }
        if (checkout.amount().compareTo(payload.amount()) != 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Webhook amount does not match the checkout");
        }
        Invoice invoice = invoiceRepository.findForPaymentByIdAndOrganizationId(
                        checkout.invoiceId(), payload.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", checkout.invoiceId()));
        requirePayable(invoice);
        invoice.setAmountPaid(invoice.getAmountPaid().add(payload.amount()));
        boolean paid = invoice.getAmountPaid().compareTo(invoice.getGrandTotal()) >= 0;
        invoice.setPaymentProgress(paid ? Invoice.PaymentProgress.PAID : Invoice.PaymentProgress.PARTIALLY_PAID);
        invoice.setStatus(paid ? Invoice.InvoiceStatus.PAID : Invoice.InvoiceStatus.PARTIALLY_PAID);
        Payment.PaymentStatus confirmed = paid ? Payment.PaymentStatus.COMPLETED : Payment.PaymentStatus.PARTIAL;
        demoCheckouts.put(payload.gatewayReference(),
                new DemoCheckout(checkout.organizationId(), checkout.invoiceId(), checkout.amount(),
                        checkout.provider(), confirmed));
        Payment payment = demoPayment(invoice, checkout, payload.gatewayReference());
        payment.setStatus(confirmed);
        payment.setPaymentDate(java.time.LocalDateTime.now());
        invoiceRepository.save(invoice);
        paymentRepository.save(payment);
        notifyAdminPayment(invoice);
        return PaymentResponse.from(payment);
    }

    private void notifyAdminPayment(Invoice invoice) {
        if (notificationService == null || invoice == null || invoice.getClient() == null) return;
        notificationService.createAdminNotification(invoice.getOrganization(), invoice.getClient(),
                "Payment received",
                "Payment received from " + invoice.getClient().getName()
                        + " for invoice " + invoice.getInvoiceNumber());
    }

    private PaymentResponse flagPayment(Payment payment, User actor, List<String> reasons, String ipAddress) {
        payment.setStatus(Payment.PaymentStatus.PENDING);
        payment.setAnomaly(true);
        payment.setAnomalyReason(String.join("; ", reasons));
        normalizeGatewayReferenceForDatabase(payment);
        Payment saved = paymentRepository.save(payment);
        anomalyService.createAlert(saved, actor, saved.getAnomalyReason());
        if (actor != null) {
            auditLogService.record(
                    "PAYMENT_ANOMALY", actor, "Payment", saved.getId().toString(),
                    ipAddress, null, null, "FLAGGED");
        }
        return PaymentResponse.from(saved);
    }

    private void normalizeGatewayReferenceForDatabase(Payment payment) {
        String reference = payment.getGatewayReference();
        if (payment.getId() == null && reference != null
                && paymentRepository.existsByGatewayReference(reference)) {
            payment.setGatewayReferenceEvidence(reference);
            payment.setGatewayReference(null);
        }
    }

    private void applyPayment(Payment payment, Invoice invoice) {
        requirePayable(invoice);
        requireOffline(payment.getPaymentMethod());
        BigDecimal remaining = invoice.outstanding();
        if (payment.getAmount().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment must be greater than zero");
        }
        if (payment.getAmount().compareTo(remaining) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment exceeds the invoice's remaining balance");
        }
        invoice.setAmountPaid(invoice.getAmountPaid().add(payment.getAmount()));
        boolean paid = invoice.getAmountPaid().compareTo(invoice.getGrandTotal()) >= 0;
        invoice.setPaymentProgress(paid ? Invoice.PaymentProgress.PAID : Invoice.PaymentProgress.PARTIALLY_PAID);
        invoice.setStatus(paid ? Invoice.InvoiceStatus.PAID : Invoice.InvoiceStatus.PARTIALLY_PAID);
        payment.setStatus(paid ? Payment.PaymentStatus.COMPLETED : Payment.PaymentStatus.PARTIAL);
        payment.setAnomaly(false);
        payment.setAnomalyReason(null);
    }

    private Invoice getInvoiceForUpdate(User actor, Long invoiceId) {
        return invoiceRepository.findForPaymentByIdAndOrganizationId(
                        invoiceId, actor.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", invoiceId));
    }

    private User getActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private void requirePayable(Invoice invoice) {
        if (invoice.getStatus() == Invoice.InvoiceStatus.DRAFT
                || invoice.getStatus() == Invoice.InvoiceStatus.CANCELLED
                || invoice.getStatus() == Invoice.InvoiceStatus.PAID
                || invoice.outstanding().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An issued invoice with an outstanding balance is required");
        }
    }

    private void validateRetry(Payment payment, RecordPaymentRequest request) {
        String reference = payment.getGatewayReference() == null
                ? payment.getGatewayReferenceEvidence() : payment.getGatewayReference();
        if (payment.getOriginalPayment() != null || payment.getAmount().compareTo(request.amount()) != 0
                || payment.getPaymentMethod() != request.paymentMethod()
                || !Objects.equals(reference, normalize(request.gatewayReference()))
                || !Objects.equals(payment.getNotes(), normalize(request.notes()))
                || (request.paymentDate() != null && !request.paymentDate().equals(payment.getPaymentDate().toLocalDate()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment request was already used with different details");
        }
    }

    private void requireOffline(Payment.PaymentMethod method) {
        if (method != Payment.PaymentMethod.CASH && method != Payment.PaymentMethod.BANK_TRANSFER) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only confirmed offline payments can be recorded here");
        }
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String appendNote(String existing, String addition) {
        if (addition == null) return existing;
        return existing == null || existing.isBlank() ? addition : existing + "\n" + addition;
    }

    private Payment demoPayment(Invoice invoice, DemoCheckout checkout,
                                String reference) {
        Payment.PaymentMethod method = checkout.provider() == GatewayCheckoutRequest.Provider.STRIPE
                ? Payment.PaymentMethod.STRIPE : Payment.PaymentMethod.PAYPAL;
        Payment payment = Payment.create(invoice.getOrganization(), invoice, checkout.amount(), method);
        payment.setGatewayReference(reference);
        payment.setBranchId(invoice.getBranchId());
        payment.setStatus(checkout.status());
        return payment;
    }

    private record DemoCheckout(Long organizationId, Long invoiceId, BigDecimal amount,
                                GatewayCheckoutRequest.Provider provider, Payment.PaymentStatus status) {}
}
