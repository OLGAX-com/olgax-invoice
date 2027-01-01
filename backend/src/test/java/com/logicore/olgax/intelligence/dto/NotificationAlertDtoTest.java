package com.logicore.olgax.intelligence.dto;

import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.intelligence.entity.NotificationAlert;
import com.logicore.olgax.payment.entity.Payment;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NotificationAlertDtoTest {

    @Test
    void fromMapsInvoiceAndPaymentIds() {
        NotificationAlert alert = mock(NotificationAlert.class);
        Invoice invoice = mock(Invoice.class);
        Payment payment = mock(Payment.class);

        LocalDateTime createdAt = LocalDateTime.now();

        when(alert.getId()).thenReturn(1L);
        when(alert.getType()).thenReturn(NotificationAlert.AlertType.PAYMENT_CONFIRMED);
        when(alert.getTitle()).thenReturn("Payment received");
        when(alert.getMessage()).thenReturn("Payment received successfully");
        when(alert.isRead()).thenReturn(false);
        when(alert.getCreatedAt()).thenReturn(createdAt);
        when(alert.getInvoice()).thenReturn(invoice);
        when(alert.getPayment()).thenReturn(payment);
        when(invoice.getId()).thenReturn(101L);
        when(payment.getId()).thenReturn(201L);

        NotificationAlertDto dto = NotificationAlertDto.from(alert);

        assertEquals(1L, dto.id());
        assertEquals(NotificationAlert.AlertType.PAYMENT_CONFIRMED, dto.type());
        assertEquals("Payment received", dto.title());
        assertEquals("Payment received successfully", dto.message());
        assertFalse(dto.isRead());
        assertEquals(createdAt, dto.createdAt());
        assertEquals(101L, dto.invoiceId());
        assertEquals(201L, dto.paymentId());
    }

    @Test
    void fromReturnsNullIdsWhenInvoiceAndPaymentAreMissing() {
        NotificationAlert alert = mock(NotificationAlert.class);

        when(alert.getInvoice()).thenReturn(null);
        when(alert.getPayment()).thenReturn(null);

        NotificationAlertDto dto = NotificationAlertDto.from(alert);

        assertNull(dto.invoiceId());
        assertNull(dto.paymentId());
    }
}
