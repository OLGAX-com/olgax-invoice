package com.logicore.olgax.billing.service;

import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.entity.InvoiceItem;
import com.logicore.olgax.billing.entity.Quotation;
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

/**
 * Provides the invoice pdf service service for the Billing module.
 *
 * @author Olgax development team
 */
@Service
public class InvoicePdfService {

/**
 * Executes the generate operation for this service.
 * @param invoice input supplied for the operation
 * @return the operation result
 */
    public byte[] generate(Invoice invoice) {
        return render(invoice, invoice.getStatus() == Invoice.InvoiceStatus.DRAFT ? "DRAFT INVOICE" : "INVOICE",
                "Invoice", "Issue date: " + invoice.getIssueDate() + "     Due date: " + invoice.getDueDate());
    }

/**
 * Executes the generate quotation operation for this service.
 * @param quote input supplied for the operation
 * @return the operation result
 */
    public byte[] generateQuotation(Quotation quote) {
        var preview = Invoice.create(quote.getOrganization(), quote.getClient(), quote.getQuotationNumber(),
                quote.getIssueDate(), quote.getValidUntil());
        preview.setDraftCurrency(quote.getCurrency());
        preview.setSubtotal(quote.getSubtotal());
        preview.setDiscountTotal(quote.getDiscountTotal());
        preview.setDiscountLabel(quote.getDiscountLabel());
        preview.setTaxTotal(quote.getTaxTotal());
        preview.setTaxLabel(quote.getTaxLabel());
        preview.setTaxRate(quote.getTaxRate());
        preview.setGrandTotal(quote.getGrandTotal());
        preview.setNotes(quote.getNotes());
        for (var item : quote.getItems()) {
            preview.getItems().add(InvoiceItem.create(
                    preview, item.getPricingItem(), item.getDescription(), item.getQuantity(), item.getUnitPrice()));
        }
        String title = quote.getStatus() == Quotation.QuotationStatus.DRAFT ? "DRAFT QUOTATION" : "QUOTATION";
        String dates = "Issue date: " + quote.getIssueDate();
        if (quote.getValidUntil() != null) {
            dates += "     Valid until: " + quote.getValidUntil();
        }
        return render(preview, title, "Quotation", dates);
    }

    private byte[] render(Invoice invoice, String title, String documentLabel, String dates) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 42, 42, 46, 46);
        try {
            PdfWriter.getInstance(document, output);
            document.open();
            Font heading = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, new Color(20, 43, 77));
            Font section = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, new Color(20, 43, 77));
            Font body = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
            Font header = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
            var details = invoice.documentDetails();

            document.add(new Paragraph(title, heading));
            document.add(new Paragraph(details.getIssuerName(), section));
            addIfPresent(document, details.getIssuerAddress(), body);
            addIfPresent(document, details.getIssuerEmail(), body);
            addIfPresent(document, details.getIssuerTaxId(), body);
            document.add(new Paragraph(" "));
            document.add(new Paragraph(documentLabel + " " + invoice.getInvoiceNumber(), section));
            document.add(new Paragraph(dates, body));
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Bill to", section));
            document.add(new Paragraph(details.getBilledName(), body));
            addIfPresent(document, details.getBilledEmail(), body);
            addIfPresent(document, details.getBilledAddress(), body);
            addIfPresent(document, details.getBilledTaxNo(), body);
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
            if (details.getIssuerBankDetails() != null && !details.getIssuerBankDetails().isBlank()) {
                document.add(new Paragraph(" "));
                document.add(new Paragraph("Payment details", section));
                document.add(new Paragraph(details.getIssuerBankDetails(), body));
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
        String currencyCode = invoice.documentDetails().getIssuedCurrency();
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
