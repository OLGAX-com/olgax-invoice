package com.olgax.invoice.payment.dto;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class GatewayCheckoutResponse {

    private String orderId;

    private String checkoutUrl;

    private Map<String, String> fields;
}