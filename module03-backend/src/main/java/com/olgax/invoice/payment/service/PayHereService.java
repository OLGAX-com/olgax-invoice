package com.olgax.invoice.payment.service;

import com.olgax.invoice.common.exception.BadRequestException;
import com.olgax.invoice.common.exception.ResourceNotFoundException;
import com.olgax.invoice.payment.dto.*;
import com.olgax.invoice.payment.entity.*;
import com.olgax.invoice.payment.repository.GatewayPaymentRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PayHereService {

    private final GatewayPaymentRepository gatewayRepository;
    private final PaymentService paymentService;

    @Value("${payhere.merchant-id}")
    private String merchantId;

    @Value("${payhere.merchant-secret}")
    private String merchantSecret;

    @Value("${payhere.checkout-url}")
    private String checkoutUrl;

    @Value("${payhere.return-url}")
    private String returnUrl;

    @Value("${payhere.cancel-url}")
    private String cancelUrl;

    @Value("${payhere.notify-url}")
    private String notifyUrl;

    @Value("${payhere.sandbox:true}")
    private boolean sandbox;

    @Transactional
    public GatewayCheckoutResponse createCheckout(
            GatewayCheckoutRequest request) {

        checkConfiguration();

        String orderId = "OLGAX-" + UUID.randomUUID();

        String currency = "LKR";

        String amount = request.getAmount()
                .setScale(2, RoundingMode.UNNECESSARY)
                .toPlainString();

        GatewayPayment gateway = new GatewayPayment();

        gateway.setOrderId(orderId);
        gateway.setOrganizationId(
                request.getOrganizationId());
        gateway.setInvoiceId(request.getInvoiceId());
        gateway.setClientId(request.getClientId());
        gateway.setAmount(request.getAmount());
        gateway.setCurrency(currency);
        gateway.setStatus(GatewayPaymentStatus.PENDING);

        gatewayRepository.save(gateway);

        String hash = md5(
                merchantId
                        + orderId
                        + amount
                        + currency
                        + md5(merchantSecret));

        Map<String, String> fields =
                new LinkedHashMap<>();

        fields.put("merchant_id", merchantId);
        fields.put("return_url",
                returnUrl + "?orderId=" + orderId);
        fields.put("cancel_url",
                cancelUrl + "?orderId=" + orderId);
        fields.put("notify_url", notifyUrl);

        fields.put("order_id", orderId);
        fields.put("items",
                "Invoice #" + request.getInvoiceId());

        fields.put("currency", currency);
        fields.put("amount", amount);

        fields.put("first_name", request.getFirstName());
        fields.put("last_name", request.getLastName());
        fields.put("email", request.getEmail());
        fields.put("phone", request.getPhone());
        fields.put("address", request.getAddress());
        fields.put("city", request.getCity());
        fields.put("country", "Sri Lanka");
        fields.put("hash", hash);

        return new GatewayCheckoutResponse(
                orderId,
                checkoutUrl,
                fields);
    }

    // Verify the gateway notification before recording payment.
    @Transactional
    public void handleNotification(
            Map<String, String> params) {

        checkConfiguration();

        String receivedMerchant =
                required(params, "merchant_id");

        String orderId =
                required(params, "order_id");

        String gatewayPaymentId =
                required(params, "payment_id");

        String amount =
                required(params, "payhere_amount");

        String currency =
                required(params, "payhere_currency");

        String statusCode =
                required(params, "status_code");

        String signature =
                required(params, "md5sig");

        if (!merchantId.equals(receivedMerchant)) {
            throw new BadRequestException(
                    "Invalid merchant");
        }

        String expectedSignature = md5(
                receivedMerchant
                        + orderId
                        + amount
                        + currency
                        + statusCode
                        + md5(merchantSecret));

        if (!MessageDigest.isEqual(
                expectedSignature.getBytes(
                        StandardCharsets.UTF_8),
                signature.getBytes(
                        StandardCharsets.UTF_8))) {

            throw new BadRequestException(
                    "Invalid payment signature");
        }

        GatewayPayment gateway =
                gatewayRepository.findForUpdate(orderId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Gateway order not found"));

        BigDecimal receivedAmount;

        try {
            receivedAmount = new BigDecimal(amount);
        } catch (NumberFormatException ex) {
            throw new BadRequestException(
                    "Invalid payment amount");
        }

        if (gateway.getAmount()
                .compareTo(receivedAmount) != 0
                || !gateway.getCurrency().equals(currency)) {

            throw new BadRequestException(
                    "Payment amount or currency mismatch");
        }

        if (gatewayPaymentId.length() > 100) {
            throw new BadRequestException(
                    "Invalid gateway payment ID");
        }

        // Do not recreate an already recorded payment.
        if (gateway.getPaymentId() != null) {

            if (!gatewayPaymentId.equals(
                    gateway.getGatewayPaymentId())) {

                throw new BadRequestException(
                        "Gateway payment ID mismatch");
            }

            if ("-3".equals(statusCode)) {
                gateway.setStatus(
                        GatewayPaymentStatus.CHARGEDBACK);
                gatewayRepository.save(gateway);
            }

            return;
        }

        switch (statusCode) {

            case "2" -> {

                if (gateway.getStatus()
                        == GatewayPaymentStatus.CHARGEDBACK) {
                    return;
                }

                PaymentRequest request =
                        new PaymentRequest();

                request.setOrganizationId(
                        gateway.getOrganizationId());

                request.setInvoiceId(
                        gateway.getInvoiceId());

                request.setClientId(
                        gateway.getClientId());

                request.setAmount(
                        gateway.getAmount());

                request.setMethod(
                        PaymentMethod.PAYHERE);

                request.setReference(
                        "PAYHERE-" + gatewayPaymentId);

                request.setPaidAt(
                        LocalDateTime.now());

                PaymentResponse payment =
                        paymentService.recordPayment(request);

                gateway.setPaymentId(payment.getId());

                gateway.setGatewayPaymentId(
                        gatewayPaymentId);

                gateway.setStatus(
                        GatewayPaymentStatus.SUCCESS);

                gateway.setCompletedAt(
                        LocalDateTime.now());
            }

            case "0" -> {
                // Preserve the current status.
            }

            case "-1" -> gateway.setStatus(
                    GatewayPaymentStatus.CANCELLED);

            case "-2" -> gateway.setStatus(
                    GatewayPaymentStatus.FAILED);

            case "-3" -> gateway.setStatus(
                    GatewayPaymentStatus.CHARGEDBACK);

            default -> throw new BadRequestException(
                    "Unknown payment status");
        }

        gatewayRepository.save(gateway);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getStatus(
            String orderId,
            Long organizationId) {

        GatewayPayment gateway = gatewayRepository
                .findByOrderIdAndOrganizationId(
                        orderId, organizationId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Gateway order not found"));

        Map<String, Object> response =
                new LinkedHashMap<>();

        response.put("orderId", gateway.getOrderId());
        response.put("invoiceId", gateway.getInvoiceId());
        response.put("amount", gateway.getAmount());
        response.put("currency", gateway.getCurrency());
        response.put("status", gateway.getStatus());
        response.put("paymentId", gateway.getPaymentId());

        return response;
    }

    private String required(
            Map<String, String> params,
            String key) {

        String value = params.get(key);

        if (value == null || value.isBlank()) {
            throw new BadRequestException(
                    "Missing parameter: " + key);
        }

        return value;
    }

    private void checkConfiguration() {

        if (!sandbox
                || !"https://sandbox.payhere.lk/pay/checkout"
                .equals(checkoutUrl)) {

            throw new BadRequestException(
                    "Only sandbox payments are enabled");
        }

        if (merchantId.isBlank()
                || merchantSecret.isBlank()) {

            throw new BadRequestException(
                    "PayHere configuration is missing");
        }

        if (notifyUrl.isBlank()) {
            throw new BadRequestException(
                    "PayHere notification URL is missing");
        }
    }

    private String md5(String value) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("MD5");

            byte[] bytes = digest.digest(
                    value.getBytes(
                            StandardCharsets.UTF_8));

            return HexFormat.of()
                    .withUpperCase()
                    .formatHex(bytes);

        } catch (NoSuchAlgorithmException ex) {

            throw new IllegalStateException(
                    "Unable to generate gateway hash", ex);
        }
    }
}