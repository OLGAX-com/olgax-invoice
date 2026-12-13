package com.logicore.olgax.billing.service;

import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.entity.InvoiceItem;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.PageSize;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.Currency;
import java.util.Locale;

@Service
public class InvoicePdfService {

    public byte[] generate(Invoice invoice) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 42, 42, 46, 46);
        try {
            PdfWriter.getInstance(document, output);
            document.open();
            Font heading = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, new Color(20, 43, 77));
            Font section = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, new Color(20, 43, 77));
            Font body = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
            Font header = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);

            document.add(new Paragraph("INVOICE", heading));
            document.add(new Paragraph(invoice.getOrganization().getName(), section));
            addIfPresent(document, invoice.getOrganization().getAddress(), body);
            addIfPresent(document, invoice.getOrganization().getEmail(), body);
            addIfPresent(document, invoice.getOrganization().getTaxId(), body);
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Invoice " + invoice.getInvoiceNumber(), section));
            document.add(new Paragraph(
                    "Issue date: " + invoice.getIssueDate() + "     Due date: " + invoice.getDueDate(), body));
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Bill to", section));
            document.add(new Paragraph(invoice.getClient().getName(), body));
            addIfPresent(document, invoice.getClient().getEmail(), body);
            addIfPresent(document, invoice.getClient().getAddress(), body);
            addIfPresent(document, invoice.getClient().getTaxNo(), body);
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(new float[] { 5.2f, 1.1f, 1.7f, 1.8f });
            table.setWidthPercentage(100);
            addHeader(table, "Description", header);
            addHeader(table, "Qty", header);
            addHeader(table, "Unit price", header);
            addHeader(table, "Amount", header);
            for (InvoiceItem item : invoice.getItems()) {
                table.addCell(new Phrase(item.getDescription(), body));
                table.addCell(new Phrase(Integer.toString(item.getQuantity()), body));
                table.addCell(new Phrase(money(invoice, item.getUnitPrice()), body));
                table.addCell(new Phrase(money(invoice, item.getLineTotal()), body));
            }
            document.add(table);
            document.add(new Paragraph(" "));

            PdfPTable totals = new PdfPTable(new float[] { 5.5f, 2.5f });
            totals.setWidthPercentage(48);
            totals.setHorizontalAlignment(PdfPTable.ALIGN_RIGHT);
            addTotal(totals, "Subtotal", money(invoice, invoice.getSubtotal()), body);
            if (invoice.getDiscountTotal().signum() > 0) {
                addTotal(totals,
                        invoice.getDiscountLabel() == null ? "Discount" : invoice.getDiscountLabel(),
                        "-" + money(invoice, invoice.getDiscountTotal()), body);
            }
            if (invoice.getTaxTotal().signum() > 0) {
                String taxName = invoice.getTaxLabel() == null ? "Tax" : invoice.getTaxLabel();
                if (invoice.getTaxRate() != null) {
                    taxName += " (" + invoice.getTaxRate().stripTrailingZeros().toPlainString() + "%)";
                }
                addTotal(totals, taxName, money(invoice, invoice.getTaxTotal()), body);
            }
            Font totalFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
            addTotal(totals, "Grand total", money(invoice, invoice.getGrandTotal()), totalFont);
            document.add(totals);
            if (invoice.getNotes() != null && !invoice.getNotes().isBlank()) {
                document.add(new Paragraph(" "));
                document.add(new Paragraph("Notes", section));
                document.add(new Paragraph(invoice.getNotes(), body));
            }
            if (invoice.getOrganization().getBankDetails() != null
                    && !invoice.getOrganization().getBankDetails().isBlank()) {
                document.add(new Paragraph(" "));
                document.add(new Paragraph("Payment details", section));
                document.add(new Paragraph(invoice.getOrganization().getBankDetails(), body));
            }
            document.close();
            return output.toByteArray();
        } catch (DocumentException exception) {
            if (document.isOpen()) {
                document.close();
            }
            throw new IllegalStateException("Could not generate invoice PDF", exception);
        }
    }

    private void addIfPresent(Document document, String value, Font font) throws DocumentException {
        if (value != null && !value.isBlank()) {
            document.add(new Paragraph(value, font));
        }
    }

    private void addHeader(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(new Color(20, 43, 77));
        cell.setPadding(7);
        table.addCell(cell);
    }

    private void addTotal(PdfPTable table, String label, String value, Font font) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, font));
        PdfPCell valueCell = new PdfPCell(new Phrase(value, font));
        labelCell.setBorderColor(Color.LIGHT_GRAY);
        valueCell.setBorderColor(Color.LIGHT_GRAY);
        labelCell.setPadding(6);
        valueCell.setPadding(6);
        valueCell.setHorizontalAlignment(PdfPCell.ALIGN_RIGHT);
        table.addCell(labelCell);
        table.addCell(valueCell);
    }

    private String money(Invoice invoice, BigDecimal amount) {
        String currencyCode = invoice.getOrganization().getCurrency();
        if (currencyCode == null || currencyCode.length() != 3) {
            return amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
        }
        try {
            return Currency.getInstance(currencyCode.toUpperCase(Locale.ROOT)).getSymbol()
                    + amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
        } catch (IllegalArgumentException exception) {
            return currencyCode + " " + amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
        }
    }
}
