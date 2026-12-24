package com.logicore.olgax.payment.service;

import com.logicore.olgax.payment.entity.Payment;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;

/**
 * Provides the payment receipt pdf service for the Payment module.
 *
 * @author Olgax development team
 */
public final class PaymentReceiptPdf {
    private PaymentReceiptPdf() {}

    public static boolean isConfirmed(Payment payment) {
        return !payment.isAnomaly() && switch (payment.getStatus()) {
            case COMPLETED, PARTIAL, REFUNDED -> true;
            case PENDING, FAILED -> false;
        };
    }

    public static byte[] generate(Payment payment) {
        if (!isConfirmed(payment) || payment.getInvoice() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A confirmed invoice payment is required");
        }
        var invoice = payment.getInvoice();
        var details = invoice.documentDetails();
        var output = new ByteArrayOutputStream();
        var document = new Document();
        try {
            PdfWriter.getInstance(document, output);
            document.open();
            document.add(new Paragraph(payment.getOriginalPayment() == null ? "PAYMENT RECEIPT" : "REFUND RECEIPT"));
            document.add(new Paragraph("Receipt " + payment.getId()));
            document.add(new Paragraph(details.getIssuerName()));
            document.add(new Paragraph("Client: " + details.getBilledName()));
            document.add(new Paragraph("Invoice: " + invoice.getInvoiceNumber()));
            document.add(new Paragraph("Transaction date: " + payment.getPaymentDate().toLocalDate()));
            document.add(new Paragraph("Method: " + payment.getPaymentMethod().name().replace('_', ' ')));
            String currency = details.getIssuedCurrency();
            document.add(new Paragraph("Amount: " + (currency == null ? "" : currency + " ")
                    + payment.getAmount().toPlainString()));
            if (payment.getGatewayReference() != null) {
                document.add(new Paragraph("Reference: " + payment.getGatewayReference()));
            }
            if (payment.getOriginalPayment() != null) {
                document.add(new Paragraph("Original payment: " + payment.getOriginalPayment().getId()));
            }
        } catch (DocumentException exception) {
            throw new IllegalStateException("Unable to render payment receipt", exception);
        } finally {
            document.close();
        }
        return output.toByteArray();
    }
}
