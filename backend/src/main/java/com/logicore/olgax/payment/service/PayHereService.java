package com.logicore.olgax.payment.service;

import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.intelligence.service.ClientPortalService;
import com.logicore.olgax.payment.dto.PayHereCheckoutResponse;
import com.logicore.olgax.payment.dto.PayHereStatusResponse;
import com.logicore.olgax.payment.entity.PayHereOrder;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.repository.PayHereOrderRepository;
import com.logicore.olgax.payment.repository.PaymentRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Service
public class PayHereService {

    private final PayHereOrderRepository orderRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final ClientPortalService clientPortalService;

    @Value("${app.payment.payhere.enabled:false}")
    private boolean enabled;

    @Value("${app.payment.payhere.merchant-id:}")
    private String merchantId;

    @Value("${app.payment.payhere.merchant-secret:}")
    private String merchantSecret;

    @Value("${app.payment.payhere.return-url:}")
    private String returnUrl;

    @Value("${app.payment.payhere.cancel-url:}")
    private String cancelUrl;

    @Value("${app.payment.payhere.notify-url:}")
    private String notifyUrl;

    public PayHereService(
            PayHereOrderRepository orderRepository,
            InvoiceRepository invoiceRepository,
            PaymentRepository paymentRepository,
            ClientPortalService clientPortalService) {

        this.orderRepository = orderRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.clientPortalService = clientPortalService;
    }

    @Transactional
    public PayHereCheckoutResponse checkout(
            String email,
            Long invoiceId) {

        requireConfigured();

        Client client = clientPortalService.resolveClient(email);

        Invoice invoice = invoiceRepository
                .findForPaymentByIdAndOrganizationId(
                        invoiceId,
                        client.getOrganization().getId())
                .filter(i -> client.getId()
                        .equals(i.getClient().getId()))
                .filter(Invoice::isVisibleInPortal)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Invoice not found"));

        if (!isPayable(invoice)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Invoice cannot be paid");
        }

        BigDecimal amount;

        try {
            amount = invoice.outstanding()
                    .setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Invoice balance requires more than two decimal places");
        }

        String currency = invoice.documentDetails()
                .getIssuedCurrency();

        if (!"LKR".equals(currency)
                && !"USD".equals(currency)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported payment currency");
        }

        PayHereOrder order = new PayHereOrder();

        order.setOrderId("OLGAX-" + UUID.randomUUID());
        order.setOrganizationId(
                client.getOrganization().getId());
        order.setBranchId(invoice.getBranchId());
        order.setInvoiceId(invoice.getId());
        order.setClientId(client.getId());
        order.setAmount(amount);
        order.setCurrency(currency);
        order.setStatus(PayHereOrder.Status.PENDING);

        orderRepository.save(order);

        String hash = md5(
                merchantId
                        + order.getOrderId()
                        + amount.toPlainString()
                        + currency
                        + md5(merchantSecret));

        return new PayHereCheckoutResponse(
                order.getOrderId(),
                merchantId,
                "https://sandbox.payhere.lk/pay/checkout",
                returnUrl,
                cancelUrl,
                notifyUrl,
                "Invoice " + invoice.getInvoiceNumber(),
                amount,
                currency,
                hash,
                client.getName(),
                "",
                client.getEmail(),
                client.getPhone(),
                client.getAddress()
        );
    }

    @Transactional(readOnly = true)
    public PayHereStatusResponse status(
            String email,
            String orderId) {

        Client client = clientPortalService.resolveClient(email);

        PayHereOrder order = orderRepository
                .findByOrderIdAndOrganizationIdAndClientId(
                        orderId,
                        client.getOrganization().getId(),
                        client.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Payment order not found"));

        return new PayHereStatusResponse(
                order.getOrderId(),
                order.getInvoiceId(),
                order.getAmount(),
                order.getCurrency(),
                order.getStatus().name(),
                order.getPaymentId()
        );
    }

    @Transactional
    public void notifyPayment(
            String receivedMerchantId,
            String orderId,
            String gatewayPaymentId,
            String receivedAmount,
            String receivedCurrency,
            String statusCode,
            String signature) {

        requireConfigured();

        if (!merchantId.equals(receivedMerchantId)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid merchant");
        }

        String expectedSignature = md5(
                receivedMerchantId
                        + orderId
                        + receivedAmount
                        + receivedCurrency
                        + statusCode
                        + md5(merchantSecret));

        if (!MessageDigest.isEqual(
                expectedSignature.getBytes(
                        StandardCharsets.UTF_8),
                signature.toUpperCase(Locale.ROOT)
                        .getBytes(StandardCharsets.UTF_8))) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Invalid payment signature");
        }

        PayHereOrder order = orderRepository
                .findForUpdateByOrderId(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Payment order not found"));

        BigDecimal amount;

        try {
            amount = new BigDecimal(receivedAmount);
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid payment amount");
        }

        if (order.getAmount().compareTo(amount) != 0
                || !order.getCurrency()
                .equals(receivedCurrency)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Payment amount or currency mismatch");
        }

        if (gatewayPaymentId.isBlank()
                || gatewayPaymentId.length() > 200) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid gateway payment ID");
        }

        // A chargeback requires manual reconciliation.
        if ("-3".equals(statusCode)) {
            order.setStatus(
                    PayHereOrder.Status.RECONCILIATION_REQUIRED);
            orderRepository.save(order);
            return;
        }

        // Prevent duplicate successful payments.
        if (order.getStatus() == PayHereOrder.Status.SUCCESS
                || order.getStatus()
                == PayHereOrder.Status.RECONCILIATION_REQUIRED) {
            return;
        }

        if ("0".equals(statusCode)) {
            return;
        }

        if ("-1".equals(statusCode)) {
            order.setStatus(PayHereOrder.Status.CANCELLED);
            orderRepository.save(order);
            return;
        }

        if ("-2".equals(statusCode)) {
            order.setStatus(PayHereOrder.Status.FAILED);
            orderRepository.save(order);
            return;
        }

        if (!"2".equals(statusCode)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unknown payment status");
        }

        order.setGatewayPaymentId(gatewayPaymentId);

        Invoice invoice = invoiceRepository
                .findForPaymentByIdAndOrganizationId(
                        order.getInvoiceId(),
                        order.getOrganizationId())
                .orElse(null);

        // Money may have been collected after the invoice
        // was paid or changed by another payment method.
        if (invoice == null
                || !Objects.equals(
                invoice.getBranchId(),
                order.getBranchId())
                || !Objects.equals(
                invoice.getClient().getId(),
                order.getClientId())
                || !Objects.equals(
                invoice.documentDetails().getIssuedCurrency(),
                order.getCurrency())
                || !isPayable(invoice)
                || amount.compareTo(invoice.outstanding()) > 0) {

            order.setStatus(
                    PayHereOrder.Status.RECONCILIATION_REQUIRED);

            orderRepository.save(order);
            return;
        }

        String reference = "PAYHERE-" + gatewayPaymentId;

        if (paymentRepository.existsByGatewayReference(reference)) {

            order.setStatus(
                    PayHereOrder.Status.RECONCILIATION_REQUIRED);

            orderRepository.save(order);
            return;
        }

        Payment payment = Payment.create(
                invoice.getOrganization(),
                invoice,
                amount,
                Payment.PaymentMethod.PAYHERE
        );

        payment.setBranchId(invoice.getBranchId());
        payment.setGatewayReference(reference);
        payment.setNotes(
                "Verified PayHere sandbox payment: "
                        + orderId);

        payment.setAnomaly(false);

        invoice.setAmountPaid(
                invoice.getAmountPaid().add(amount));

        boolean fullyPaid = invoice.getAmountPaid()
                .compareTo(invoice.getGrandTotal()) >= 0;

        invoice.setStatus(
                fullyPaid
                        ? Invoice.InvoiceStatus.PAID
                        : Invoice.InvoiceStatus.PARTIALLY_PAID);

        invoice.setPaymentProgress(
                fullyPaid
                        ? Invoice.PaymentProgress.PAID
                        : Invoice.PaymentProgress.PARTIALLY_PAID);

        payment.setStatus(
                fullyPaid
                        ? Payment.PaymentStatus.COMPLETED
                        : Payment.PaymentStatus.PARTIAL);

        Payment saved = paymentRepository.save(payment);

        order.setPaymentId(saved.getId());
        order.setStatus(PayHereOrder.Status.SUCCESS);

        orderRepository.save(order);
    }

    private boolean isPayable(Invoice invoice) {

        return (
                invoice.getStatus() == Invoice.InvoiceStatus.SENT
                        || invoice.getStatus()
                        == Invoice.InvoiceStatus.PARTIALLY_PAID
                        || invoice.getStatus()
                        == Invoice.InvoiceStatus.OVERDUE
        ) && invoice.outstanding().signum() > 0;
    }

    private void requireConfigured() {

        if (!enabled
                || merchantId.isBlank()
                || merchantSecret.isBlank()
                || returnUrl.isBlank()
                || cancelUrl.isBlank()
                || notifyUrl.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "PayHere sandbox is not configured");
        }
    }

    private static String md5(String value) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("MD5");

            byte[] bytes = digest.digest(
                    value.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of()
                    .withUpperCase()
                    .formatHex(bytes);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "Payment hash generation failed",
                    exception);
        }
    }
}