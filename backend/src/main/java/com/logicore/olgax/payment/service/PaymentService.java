package com.logicore.olgax.payment.service;

import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.repository.UserRepository;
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

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class PaymentService {

    private final UserRepository userRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentAnomalyService anomalyService;
    private final AuditLogService auditLogService;
    private final String webhookSecret;

    public PaymentService(
            UserRepository userRepository,
            InvoiceRepository invoiceRepository,
            PaymentRepository paymentRepository,
            PaymentAnomalyService anomalyService,
            AuditLogService auditLogService,
            @Value("${app.payment.webhook-secret:}") String webhookSecret) {
        this.userRepository = userRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.anomalyService = anomalyService;
        this.auditLogService = auditLogService;
        this.webhookSecret = webhookSecret;
    }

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

    @Transactional(readOnly = true)
    public List<PaymentResponse> anomalies(String email) {
        Long organizationId = getActor(email).getOrganization().getId();
        return paymentRepository.findAllByOrganizationIdAndIsAnomalyTrueAndStatusOrderByPaymentDateDesc(
                        organizationId, Payment.PaymentStatus.PENDING)
                .stream().map(PaymentResponse::from).toList();
    }

    @Transactional
    public PaymentResponse record(String email, RecordPaymentRequest request, String ipAddress) {
        User actor = getActor(email);
        Invoice invoice = getInvoiceForUpdate(actor, request.invoiceId());
        Payment payment = Payment.create(
                actor.getOrganization(), invoice, request.amount(), request.paymentMethod());
        payment.setGatewayReference(normalize(request.gatewayReference()));
        payment.setNotes(normalize(request.notes()));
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
        return PaymentResponse.from(saved);
    }

    @Transactional
    public PaymentResponse refund(String email, Long paymentId, RefundRequest request, String ipAddress) {
        User actor = getActor(email);
        Payment original = paymentRepository.findForUpdateByIdAndOrganizationId(
                        paymentId, actor.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment", "id", paymentId));
        if (original.getOriginalPayment() != null
                || original.getStatus() == Payment.PaymentStatus.REFUNDED
                || original.isAnomaly()
                || (original.getStatus() != Payment.PaymentStatus.COMPLETED
                    && original.getStatus() != Payment.PaymentStatus.PARTIAL)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This payment is not eligible for a refund");
        }

        Invoice invoice = getInvoiceForUpdate(actor, original.getInvoice().getId());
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
        refund.setOriginalPayment(original);
        refund.setStatus(Payment.PaymentStatus.REFUNDED);
        refund.setRefundReason(request.reason().trim());
        refund.setNotes("Refund of payment " + original.getId());

        invoice.setAmountPaid(invoice.getAmountPaid().subtract(request.refundAmount()));
        if (invoice.getAmountPaid().signum() == 0) {
            invoice.setStatus(invoice.getDueDate().isBefore(LocalDate.now())
                    ? Invoice.InvoiceStatus.OVERDUE : Invoice.InvoiceStatus.SENT);
        } else {
            invoice.setStatus(invoice.getAmountPaid().compareTo(invoice.getGrandTotal()) >= 0
                    ? Invoice.InvoiceStatus.PAID : Invoice.InvoiceStatus.PARTIALLY_PAID);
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
        return PaymentResponse.from(approved);
    }

    @Transactional
    public GatewayCheckoutResponse checkout(String email, GatewayCheckoutRequest request) {
        User actor = getActor(email);
        Invoice invoice = getInvoiceForUpdate(actor, request.invoiceId());
        if (invoice.getStatus() == Invoice.InvoiceStatus.CANCELLED
                || invoice.getStatus() == Invoice.InvoiceStatus.PAID) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This invoice cannot accept a checkout");
        }
        BigDecimal amount = invoice.getGrandTotal().subtract(invoice.getAmountPaid());
        if (amount.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This invoice has no remaining balance");
        }

        Payment.PaymentMethod method = toPaymentMethod(request.provider());
        String reference;
        do {
            reference = request.provider().name() + "-" + UUID.randomUUID();
        } while (paymentRepository.existsByGatewayReference(reference));

        Payment payment = Payment.create(actor.getOrganization(), invoice, amount, method);
        payment.setGatewayReference(reference);
        payment.setStatus(Payment.PaymentStatus.PENDING);
        paymentRepository.save(payment);

        String checkoutUrl = "http://localhost:5173/#/payments?testCheckout="
                + reference + "&provider=" + request.provider().name();
        return new GatewayCheckoutResponse(
                checkoutUrl, reference, request.provider(), amount, actor.getOrganization().getId());
    }

    @Transactional
    public PaymentResponse processWebhook(WebhookPayload payload) {
        verifyWebhook(payload);
        Payment.PaymentMethod method = toPaymentMethod(payload.provider());
        Payment payment = paymentRepository
                .findFirstByOrganizationIdAndGatewayReferenceAndPaymentMethodOrderByIdDesc(
                        payload.organizationId(), payload.gatewayReference(), method)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payment", "gatewayReference", payload.gatewayReference()));

        if (payload.status() == WebhookPayload.EventStatus.FAILED) {
            if (payment.getStatus() == Payment.PaymentStatus.FAILED) {
                return PaymentResponse.from(payment);
            }
            if (payment.getStatus() != Payment.PaymentStatus.PENDING) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment is no longer pending");
            }
            payment.setStatus(Payment.PaymentStatus.FAILED);
            auditWebhook("PAYMENT_GATEWAY_FAILED", payment);
            return PaymentResponse.from(paymentRepository.save(payment));
        }

        if (payment.getStatus() == Payment.PaymentStatus.COMPLETED
                || payment.getStatus() == Payment.PaymentStatus.PARTIAL) {
            if (payment.getAmount().compareTo(payload.amount()) == 0) {
                return PaymentResponse.from(payment);
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A completed payment cannot be changed");
        }
        if (payment.getStatus() != Payment.PaymentStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment is no longer pending");
        }
        User systemActor = getSystemActor(payment.getOrganization().getId());
        if (payment.isAnomaly()) {
            return PaymentResponse.from(payment);
        }
        if (payment.getAmount().compareTo(payload.amount()) != 0) {
            String reason = "Gateway amount mismatch: received " + payload.amount()
                    + " but checkout expected " + payment.getAmount();
            payment.setAnomaly(true);
            payment.setAnomalyReason(reason);
            Payment flagged = paymentRepository.save(payment);
            anomalyService.createAlert(flagged, systemActor, reason);
            auditLogService.record(
                    "PAYMENT_ANOMALY", systemActor, "Payment", flagged.getId().toString(),
                    null, null, null, "FLAGGED");
            return PaymentResponse.from(flagged);
        }

        List<String> reasons = anomalyService.evaluate(payment);
        if (!reasons.isEmpty()) {
            return flagPayment(payment, systemActor, reasons, null);
        }
        Invoice invoice = invoiceRepository.findForPaymentByIdAndOrganizationId(
                        payment.getInvoice().getId(), payment.getOrganization().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", payment.getInvoice().getId()));
        applyPayment(payment, invoice);
        Payment saved = paymentRepository.save(payment);
        auditLogService.record(
                "PAYMENT_GATEWAY_SUCCEEDED", systemActor, "Payment", saved.getId().toString(),
                null, null, null, "SUCCESS");
        return PaymentResponse.from(saved);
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
        BigDecimal remaining = invoice.getGrandTotal().subtract(invoice.getAmountPaid()).max(BigDecimal.ZERO);
        if (payment.getAmount().compareTo(remaining) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment exceeds the invoice's remaining balance");
        }
        invoice.setAmountPaid(invoice.getAmountPaid().add(payment.getAmount()));
        boolean paid = invoice.getAmountPaid().compareTo(invoice.getGrandTotal()) >= 0;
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

    private User getSystemActor(Long organizationId) {
        return userRepository.findFirstByOrganizationIdAndRoleInOrderByFullNameAsc(
                        organizationId, List.of(RoleType.ADMIN, RoleType.MANAGER))
                .orElseThrow(() -> new IllegalStateException(
                        "Cannot record a payment webhook without an organization administrator"));
    }

    private void auditWebhook(String action, Payment payment) {
        User actor = getSystemActor(payment.getOrganization().getId());
        auditLogService.record(
                action, actor, "Payment", payment.getId().toString(),
                null, null, null, "SUCCESS");
    }

    private void verifyWebhook(WebhookPayload payload) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Payment webhook verification is not configured");
        }
        String canonical = payload.organizationId() + "|"
                + payload.provider().name() + "|"
                + payload.gatewayReference() + "|"
                + payload.status().name() + "|"
                + payload.amount().stripTrailingZeros().toPlainString();
        String expected = hmacSha256(canonical, webhookSecret);
        String received = payload.signature().toLowerCase(Locale.ROOT);
        if (!MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.US_ASCII),
                received.getBytes(StandardCharsets.US_ASCII))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid payment webhook signature");
        }
    }

    private String hmacSha256(String value, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to verify payment webhook signature", exception);
        }
    }

    private Payment.PaymentMethod toPaymentMethod(GatewayCheckoutRequest.Provider provider) {
        return provider == GatewayCheckoutRequest.Provider.STRIPE
                ? Payment.PaymentMethod.STRIPE : Payment.PaymentMethod.PAYPAL;
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String appendNote(String existing, String addition) {
        if (addition == null) return existing;
        return existing == null || existing.isBlank() ? addition : existing + "\n" + addition;
    }
}
