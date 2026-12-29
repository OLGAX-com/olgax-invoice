package com.logicore.olgax.intelligence.dto;

import java.math.BigDecimal;
import java.util.List;

public record PortalDashboardResponse(
        String clientName,
        BigDecimal totalInvoiced,
        BigDecimal totalPaid,
        BigDecimal outstandingBalance,
        List<PortalInvoiceDto> invoices,
        List<PortalPaymentDto> payments,
        boolean demoCheckoutEnabled,
        List<CurrencyBalance> balances,
        List<PortalQuotationDto> quotations,
        List<NotificationAlertDto> notifications) {
    public record CurrencyBalance(String currency, BigDecimal invoiced, BigDecimal paid, BigDecimal outstanding) {}
}
