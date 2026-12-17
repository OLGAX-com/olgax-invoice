package com.olgax.invoice.payment.service;

import com.olgax.invoice.payment.dto.PaymentResponse;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfWriter;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;

@Service
@RequiredArgsConstructor
public class PaymentReceiptService {

    private final PaymentService paymentService;

    public byte[] generateReceipt(
            Long paymentId,
            Long organizationId) {

        PaymentResponse payment =
                paymentService.getPaymentById(
                        paymentId, organizationId);

        ByteArrayOutputStream output =
                new ByteArrayOutputStream();

        Document document = new Document(
                PageSize.A4, 45, 45, 45, 45);

        try {

            PdfWriter.getInstance(document, output);
            document.open();

            Color navy = new Color(20, 43, 77);

            Font titleFont = FontFactory.getFont(
                    FontFactory.HELVETICA_BOLD,
                    26, navy);

            Font headingFont = FontFactory.getFont(
                    FontFactory.HELVETICA_BOLD,
                    18, navy);

            Font normalFont = FontFactory.getFont(
                    FontFactory.HELVETICA, 11);

            Paragraph brand =
                    new Paragraph("OLGAX", titleFont);

            brand.setAlignment(Element.ALIGN_CENTER);
            document.add(brand);

            Paragraph subtitle = new Paragraph(
                    "Invoice & Expense Management",
                    normalFont);

            subtitle.setAlignment(Element.ALIGN_CENTER);
            document.add(subtitle);

            Paragraph heading = new Paragraph(
                    "PAYMENT RECORD RECEIPT",
                    headingFont);

            heading.setAlignment(Element.ALIGN_CENTER);
            heading.setSpacingBefore(25);
            heading.setSpacingAfter(20);

            document.add(heading);

            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{1, 2});

            addRow(table, "Receipt Number",
                    String.format("REC-%06d",
                            payment.getId()));

            addRow(table, "Payment ID",
                    String.valueOf(payment.getId()));

            addRow(table, "Organization ID",
                    String.valueOf(organizationId));

            addRow(table, "Invoice ID",
                    payment.getInvoiceId() == null
                            ? "Not linked"
                            : payment.getInvoiceId().toString());

            addRow(table, "Client ID",
                    String.valueOf(payment.getClientId()));

            addRow(table, "Payment Method",
                    payment.getMethod().name()
                            .replace("_", " "));

            addRow(table, "Transaction Reference",
                    payment.getReference());

            addRow(table, "Payment Date",
                    payment.getPaidAt().format(
                            DateTimeFormatter.ofPattern(
                                    "dd MMM yyyy, HH:mm")));

            addRow(table, "Matching Status",
                    payment.getMatchStatus().name());

            document.add(table);

            Paragraph amount = new Paragraph(
                    "Recorded Amount: "
                            + payment.getAmount().toPlainString(),
                    headingFont);

            amount.setSpacingBefore(25);
            amount.setAlignment(Element.ALIGN_RIGHT);

            document.add(amount);

            Paragraph note = new Paragraph(
                    "This document confirms a payment record "
                            + "in the system. It does not independently "
                            + "confirm bank settlement or refund status.",
                    normalFont);

            note.setSpacingBefore(30);
            document.add(note);

            Paragraph footer = new Paragraph(
                    "Computer-generated document | OLGAX",
                    normalFont);

            footer.setAlignment(Element.ALIGN_CENTER);
            footer.setSpacingBefore(20);

            document.add(footer);

            document.close();

            return output.toByteArray();

        } catch (DocumentException ex) {

            throw new IllegalStateException(
                    "Unable to generate payment receipt", ex);

        } finally {

            if (document.isOpen()) {
                document.close();
            }
        }
    }

    private void addRow(
            PdfPTable table,
            String label,
            String value) {

        Font labelFont = FontFactory.getFont(
                FontFactory.HELVETICA_BOLD, 11);

        PdfPCell labelCell = new PdfPCell(
                new Phrase(label, labelFont));

        labelCell.setBackgroundColor(
                new Color(244, 246, 249));

        labelCell.setPadding(10);

        PdfPCell valueCell = new PdfPCell(
                new Phrase(value == null ? "-" : value));

        valueCell.setPadding(10);

        table.addCell(labelCell);
        table.addCell(valueCell);
    }
}