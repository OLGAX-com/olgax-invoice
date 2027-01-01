package com.logicore.olgax.intelligence.service;

import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.intelligence.dto.FinancialReportResponse;
import com.logicore.olgax.intelligence.dto.FinancialReportResponse.ReportType;
import com.logicore.olgax.payment.entity.Expense;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.repository.ExpenseRepository;
import com.logicore.olgax.payment.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Provides the reporting service service for the Intelligence module.
 *
 * @author Olgax development team
 */
@Service
public class ReportingService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final UserRepository userRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final ExpenseRepository expenseRepository;

/**
 * Executes the reporting service operation for this service.
 * @param userRepository input supplied for the operation
 * @param invoiceRepository input supplied for the operation
 * @param paymentRepository input supplied for the operation
 * @param expenseRepository input supplied for the operation
 */
    public ReportingService(
            UserRepository userRepository,
            InvoiceRepository invoiceRepository,
            PaymentRepository paymentRepository,
            ExpenseRepository expenseRepository) {
        this.userRepository = userRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.expenseRepository = expenseRepository;
    }

/**
 * Executes the generate operation for this service.
 * @param email input supplied for the operation
 * @param type input supplied for the operation
 * @param from input supplied for the operation
 * @param to input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public FinancialReportResponse generate(String email, ReportType type, LocalDate from, LocalDate to) {
        return generate(email, type, from, to, null);
    }

/**
 * Executes the generate operation for this service.
 * @param email input supplied for the operation
 * @param type input supplied for the operation
 * @param from input supplied for the operation
 * @param to input supplied for the operation
 * @param branchId input supplied for the operation
 * @return the operation result
 */
    @Transactional(readOnly = true)
    public FinancialReportResponse generate(String email, ReportType type, LocalDate from, LocalDate to, Long branchId) {
        User actor = getActor(email);
        LocalDate start = from == null ? LocalDate.of(1970, 1, 1) : from;
        LocalDate end = to == null ? LocalDate.now() : to;
        if (start.isAfter(end)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "The report start date must not be after its end date");
        }
        Long organizationId = actor.getOrganization().getId();
        return switch (type) {
            case INCOME_STATEMENT -> incomeStatement(organizationId, branchId, start, end);
            case TAX_SUMMARY -> taxSummary(organizationId, branchId, start, end);
            case AGING_REPORT -> agingReport(actor, end, branchId);
        };
    }

/**
 * Executes the export csv operation for this service.
 * @param report input supplied for the operation
 * @return the operation result
 */
    public byte[] exportCsv(FinancialReportResponse report) {
        List<String> columns;
        if (!report.rows().isEmpty()) {
            columns = new ArrayList<>(report.rows().get(0).keySet());
        } else {
            columns = switch (report.reportType()) {
                case INCOME_STATEMENT -> List.of("month", "currency", "netReceipts", "paidExpenses", "netCash");
                case TAX_SUMMARY -> List.of("currency", "taxLabel", "taxRate", "taxableSubtotal", "invoicedTax");
                case AGING_REPORT -> List.of("invoiceNumber", "clientName", "dueDate", "daysOverdue", "amountDue", "bucket", "currency");
            };
        }
        StringBuilder csv = new StringBuilder();
        appendCsvRow(csv, columns);
        for (Map<String, Object> row : report.rows()) {
            appendCsvRow(csv, columns.stream()
                    .map(column -> formatCsvValue(row.get(column)))
                    .toList());
        }
        if (!report.totals().isEmpty()) {
            csv.append("\r\n");
            appendCsvRow(csv, List.of("total", "value"));
            report.totals().forEach((key, value) -> appendCsvRow(csv, List.of(key, value.toPlainString())));
        }
        return csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private FinancialReportResponse incomeStatement(Long organizationId, Long branchId, LocalDate from, LocalDate to) {
        Map<String, MonthlyTotals> monthly = new TreeMap<>();
        for (Payment payment : paymentRepository.findAllByOrganizationIdOrderByPaymentDateDesc(organizationId)) {
            if (branchId != null && (payment.getBranchId() == null || !branchId.equals(payment.getBranchId()))) continue;
            LocalDate date = payment.getPaymentDate().toLocalDate();
            if (date.isBefore(from) || date.isAfter(to)) {
                continue;
            }
            BigDecimal net = isSettledOriginalPayment(payment) ? payment.getAmount()
                    : payment.getOriginalPayment() != null && payment.getStatus() == Payment.PaymentStatus.REFUNDED
                            ? payment.getAmount().negate() : ZERO;
            if (net.signum() != 0) {
                String currency = currency(payment.getInvoice() == null ? null
                        : payment.getInvoice().documentDetails().getIssuedCurrency());
                monthly.computeIfAbsent(YearMonth.from(date) + "|" + currency, ignored -> new MonthlyTotals())
                        .revenue = monthly.get(YearMonth.from(date) + "|" + currency).revenue.add(net);
            }
        }
        for (Expense expense : expenseRepository.findAllByOrganizationIdAndPaidOnBetweenOrderByPaidOnDesc(
                organizationId, from, to)) {
            if (branchId != null && !branchId.equals(expense.getBranchId())) continue;
            String key = YearMonth.from(expense.getPaidOn()) + "|" + currency(expense.getCurrency());
            MonthlyTotals value = monthly.computeIfAbsent(key, ignored -> new MonthlyTotals());
            value.expenses = value.expenses.add(expense.getAmount());
        }

        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, MonthlyTotals> item : monthly.entrySet()) {
            String[] dimensions = item.getKey().split("\\|", 2);
            String currency = dimensions[1];
            MonthlyTotals value = item.getValue();
            BigDecimal net = value.revenue.subtract(value.expenses);
            totals.merge(currency + " net receipts", value.revenue, BigDecimal::add);
            totals.merge(currency + " paid expenses", value.expenses, BigDecimal::add);
            totals.merge(currency + " net cash", net, BigDecimal::add);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("month", dimensions[0]);
            row.put("currency", currency);
            row.put("netReceipts", value.revenue);
            row.put("paidExpenses", value.expenses);
            row.put("netCash", net);
            rows.add(row);
        }
        return new FinancialReportResponse(ReportType.INCOME_STATEMENT, LocalDateTime.now(), rows, totals);
    }

    private FinancialReportResponse taxSummary(Long organizationId, Long branchId, LocalDate from, LocalDate to) {
        Map<String, TaxTotals> grouped = new TreeMap<>();
        for (Invoice invoice : invoiceRepository.findAllByOrganizationIdOrderByIssueDateDesc(organizationId)) {
            if (branchId != null && !branchId.equals(invoice.getBranchId())) continue;
            if (invoice.getIssueDate().isBefore(from) || invoice.getIssueDate().isAfter(to)
                    || invoice.getIssuedAt() == null
                    || (invoice.getVoidedAt() != null && !invoice.getVoidedAt().toLocalDate().isAfter(to))) {
                continue;
            }
            String label = invoice.getTaxLabel() == null || invoice.getTaxLabel().isBlank() ? "Tax" : invoice.getTaxLabel();
            String rate = invoice.getTaxRate() == null ? "0" : invoice.getTaxRate().stripTrailingZeros().toPlainString();
            String currency = currency(invoice.documentDetails().getIssuedCurrency());
            String key = currency + "|" + rate + "|" + label;
            TaxTotals totals = grouped.computeIfAbsent(key, ignored -> new TaxTotals(label, invoice.getTaxRate()));
            totals.taxableSubtotal = totals.taxableSubtotal.add(
                    invoice.getSubtotal().subtract(invoice.getDiscountTotal()).max(ZERO));
            totals.invoicedTax = totals.invoicedTax.add(invoice.getTaxTotal());
        }
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (var group : grouped.entrySet()) {
            String currency = group.getKey().split("\\|", 2)[0];
            TaxTotals value = group.getValue();
            totals.merge(currency + " taxable subtotal", value.taxableSubtotal, BigDecimal::add);
            totals.merge(currency + " invoiced tax", value.invoicedTax, BigDecimal::add);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("currency", currency);
            row.put("taxLabel", value.label);
            row.put("taxRate", value.rate == null ? BigDecimal.ZERO : value.rate);
            row.put("taxableSubtotal", value.taxableSubtotal);
            row.put("invoicedTax", value.invoicedTax);
            rows.add(row);
        }
        return new FinancialReportResponse(ReportType.TAX_SUMMARY, LocalDateTime.now(), rows, totals);
    }

    private String currency(String value) {
        return value == null || value.isBlank() ? "Unspecified" : value;
    }

    private FinancialReportResponse agingReport(User actor, LocalDate to, Long branchId) {
        Long organizationId = actor.getOrganization().getId();
        String timezone = actor.getOrganization().getTimezone();
        var zone = timezone == null || timezone.isBlank() ? java.time.ZoneOffset.UTC : java.time.ZoneId.of(timezone);
        LocalDate today = LocalDate.now(zone);
        LocalDate asOf = to.isAfter(today) ? today : to;
        var cutoff = asOf.plusDays(1).atStartOfDay(zone)
                .withZoneSameInstant(java.time.ZoneOffset.UTC).toLocalDateTime();

        Map<Long, BigDecimal> paidAtCutoff = new java.util.HashMap<>();
        for (Payment payment : paymentRepository.findAllByOrganizationIdOrderByPaymentDateDesc(organizationId)) {
            if (branchId != null && (payment.getBranchId() == null || !branchId.equals(payment.getBranchId()))) continue;
            if (payment.getInvoice() == null || payment.getPaymentDate().toLocalDate().isAfter(asOf)) {
                continue;
            }
            if (isSettledOriginalPayment(payment)) {
                paidAtCutoff.merge(payment.getInvoice().getId(), payment.getAmount(), BigDecimal::add);
            } else if (payment.getOriginalPayment() != null && payment.getStatus() == Payment.PaymentStatus.REFUNDED) {
                paidAtCutoff.merge(payment.getInvoice().getId(), payment.getAmount().negate(), BigDecimal::add);
            }
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        for (Invoice invoice : invoiceRepository.findAllByOrganizationIdOrderByIssueDateDesc(organizationId)) {
            if (branchId != null && !branchId.equals(invoice.getBranchId())) continue;
            if (invoice.getIssuedAt() == null || invoice.getIssueDate().isAfter(asOf)
                    || (invoice.getVoidedAt() != null && invoice.getVoidedAt().isBefore(cutoff))) {
                continue;
            }
            BigDecimal amountDue = invoice.getGrandTotal()
                    .subtract(paidAtCutoff.getOrDefault(invoice.getId(), ZERO)).max(ZERO);
            if (amountDue.signum() <= 0) {
                continue;
            }
            long daysOverdue = java.time.temporal.ChronoUnit.DAYS.between(invoice.getDueDate(), asOf);
            String bucket = daysOverdue <= 0 ? "Current" : daysOverdue <= 30 ? "1-30"
                    : daysOverdue <= 60 ? "31-60" : daysOverdue <= 90 ? "61-90" : "90+";
            var details = invoice.documentDetails();
            String currency = details.getIssuedCurrency() == null ? "Unspecified" : details.getIssuedCurrency();
            totals.merge(currency + " " + bucket, amountDue, BigDecimal::add);
            totals.merge(currency + " total outstanding", amountDue, BigDecimal::add);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("invoiceNumber", invoice.getInvoiceNumber());
            row.put("clientName", details.getBilledName());
            row.put("dueDate", invoice.getDueDate());
            row.put("daysOverdue", Math.max(0, daysOverdue));
            row.put("amountDue", amountDue);
            row.put("bucket", bucket);
            row.put("currency", currency);
            rows.add(row);
        }
        rows.sort(Comparator.comparingLong((Map<String, Object> row) -> (Long) row.get("daysOverdue")).reversed());
        return new FinancialReportResponse(ReportType.AGING_REPORT, LocalDateTime.now(), rows, totals);
    }

    private boolean isSettledOriginalPayment(Payment payment) {
        return payment.getOriginalPayment() == null
                && !payment.isAnomaly()
                && (payment.getStatus() == Payment.PaymentStatus.COMPLETED
                        || payment.getStatus() == Payment.PaymentStatus.PARTIAL
                        || payment.getStatus() == Payment.PaymentStatus.REFUNDED);
    }

    private void appendCsvRow(StringBuilder csv, List<String> values) {
        for (int index = 0; index < values.size(); index++) {
            if (index > 0) {
                csv.append(',');
            }
            csv.append(escapeCsv(values.get(index)));
        }
        csv.append("\r\n");
    }

    private String formatCsvValue(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.setScale(4, RoundingMode.HALF_UP).toPlainString();
        }
        return value.toString();
    }

    private String escapeCsv(String value) {
        if (value.matches("^[=+@].*") || (value.startsWith("-") && !value.matches("-?\\d+(\\.\\d+)?"))) {
            value = "'" + value;
        }
        if (value.indexOf(',') >= 0 || value.indexOf('"') >= 0 || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private User getActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private static class MonthlyTotals {
        private BigDecimal revenue = ZERO;
        private BigDecimal expenses = ZERO;
    }

    private static class TaxTotals {
        private final String label;
        private final BigDecimal rate;
        private BigDecimal taxableSubtotal = ZERO;
        private BigDecimal invoicedTax = ZERO;

        private TaxTotals(String label, BigDecimal rate) {
            this.label = label;
            this.rate = rate;
        }
    }
}
