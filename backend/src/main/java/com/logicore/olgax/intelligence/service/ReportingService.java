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

@Service
public class ReportingService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final UserRepository userRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final ExpenseRepository expenseRepository;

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

    @Transactional(readOnly = true)
    public FinancialReportResponse generate(String email, ReportType type, LocalDate from, LocalDate to) {
        User actor = getActor(email);
        LocalDate start = from == null ? LocalDate.of(1970, 1, 1) : from;
        LocalDate end = to == null ? LocalDate.now() : to;
        if (start.isAfter(end)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "The report start date must not be after its end date");
        }
        Long organizationId = actor.getOrganization().getId();
        return switch (type) {
            case INCOME_STATEMENT -> incomeStatement(organizationId, start, end);
            case TAX_SUMMARY -> taxSummary(organizationId, start, end);
            case AGING_REPORT -> agingReport(organizationId, start, end);
        };
    }

    public byte[] exportCsv(FinancialReportResponse report) {
        List<String> columns;
        if (!report.rows().isEmpty()) {
            columns = new ArrayList<>(report.rows().get(0).keySet());
        } else {
            columns = switch (report.reportType()) {
                case INCOME_STATEMENT -> List.of("month", "revenue", "expenses", "netIncome");
                case TAX_SUMMARY -> List.of("taxLabel", "taxRate", "taxableSubtotal", "taxCollected");
                case AGING_REPORT -> List.of("invoiceNumber", "clientName", "dueDate", "daysOverdue", "amountDue", "bucket");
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

    private FinancialReportResponse incomeStatement(Long organizationId, LocalDate from, LocalDate to) {
        Map<YearMonth, MonthlyTotals> monthly = new TreeMap<>();
        for (Payment payment : paymentRepository.findAllByOrganizationIdOrderByPaymentDateDesc(organizationId)) {
            LocalDate date = payment.getPaymentDate().toLocalDate();
            if (date.isBefore(from) || date.isAfter(to)) {
                continue;
            }
            if (isSettledOriginalPayment(payment)) {
                monthly.computeIfAbsent(YearMonth.from(date), ignored -> new MonthlyTotals())
                        .revenue = monthly.get(YearMonth.from(date)).revenue.add(payment.getAmount());
            } else if (payment.getOriginalPayment() != null
                    && payment.getStatus() == Payment.PaymentStatus.REFUNDED) {
                monthly.computeIfAbsent(YearMonth.from(date), ignored -> new MonthlyTotals())
                        .revenue = monthly.get(YearMonth.from(date)).revenue.subtract(payment.getAmount());
            }
        }
        for (Expense expense : expenseRepository.findAllByOrganizationIdAndExpenseDateBetweenOrderByExpenseDateDesc(
                organizationId, from, to)) {
            YearMonth month = YearMonth.from(expense.getExpenseDate());
            MonthlyTotals totals = monthly.computeIfAbsent(month, ignored -> new MonthlyTotals());
            totals.expenses = totals.expenses.add(expense.getAmount());
        }

        BigDecimal revenue = ZERO;
        BigDecimal expenses = ZERO;
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<YearMonth, MonthlyTotals> item : monthly.entrySet()) {
            MonthlyTotals value = item.getValue();
            revenue = revenue.add(value.revenue);
            expenses = expenses.add(value.expenses);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("month", item.getKey().toString());
            row.put("revenue", value.revenue);
            row.put("expenses", value.expenses);
            row.put("netIncome", value.revenue.subtract(value.expenses));
            rows.add(row);
        }
        return new FinancialReportResponse(
                ReportType.INCOME_STATEMENT,
                LocalDateTime.now(),
                rows,
                linkedTotals("revenue", revenue, "expenses", expenses,
                        "netIncome", revenue.subtract(expenses)));
    }

    private FinancialReportResponse taxSummary(Long organizationId, LocalDate from, LocalDate to) {
        Map<String, TaxTotals> grouped = new TreeMap<>();
        for (Invoice invoice : invoiceRepository.findAllByOrganizationIdOrderByIssueDateDesc(organizationId)) {
            if (invoice.getIssueDate().isBefore(from)
                    || invoice.getIssueDate().isAfter(to)
                    || invoice.getStatus() == Invoice.InvoiceStatus.DRAFT
                    || invoice.getStatus() == Invoice.InvoiceStatus.CANCELLED) {
                continue;
            }
            String label = invoice.getTaxLabel() == null || invoice.getTaxLabel().isBlank()
                    ? "Tax" : invoice.getTaxLabel();
            String rate = invoice.getTaxRate() == null
                    ? "0" : invoice.getTaxRate().stripTrailingZeros().toPlainString();
            String key = label + "|" + rate;
            TaxTotals totals = grouped.computeIfAbsent(key, ignored -> new TaxTotals(label, invoice.getTaxRate()));
            totals.taxableSubtotal = totals.taxableSubtotal.add(
                    invoice.getSubtotal().subtract(invoice.getDiscountTotal()).max(ZERO));
            totals.taxCollected = totals.taxCollected.add(invoice.getTaxTotal());
        }
        BigDecimal taxableSubtotal = ZERO;
        BigDecimal taxCollected = ZERO;
        List<Map<String, Object>> rows = new ArrayList<>();
        for (TaxTotals value : grouped.values()) {
            taxableSubtotal = taxableSubtotal.add(value.taxableSubtotal);
            taxCollected = taxCollected.add(value.taxCollected);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("taxLabel", value.label);
            row.put("taxRate", value.rate == null ? BigDecimal.ZERO : value.rate);
            row.put("taxableSubtotal", value.taxableSubtotal);
            row.put("taxCollected", value.taxCollected);
            rows.add(row);
        }
        return new FinancialReportResponse(
                ReportType.TAX_SUMMARY,
                LocalDateTime.now(),
                rows,
                linkedTotals("taxableSubtotal", taxableSubtotal, "taxCollected", taxCollected));
    }

    private FinancialReportResponse agingReport(Long organizationId, LocalDate from, LocalDate to) {
        LocalDate asOf = to.isAfter(LocalDate.now()) ? LocalDate.now() : to;
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, BigDecimal> buckets = new LinkedHashMap<>();
        buckets.put("0-30", ZERO);
        buckets.put("31-60", ZERO);
        buckets.put("61-90", ZERO);
        buckets.put("90+", ZERO);
        for (Invoice invoice : invoiceRepository.findAllByOrganizationIdOrderByIssueDateDesc(organizationId)) {
            if (invoice.getDueDate().isBefore(from)
                    || !invoice.getDueDate().isBefore(asOf)
                    || invoice.getStatus() == Invoice.InvoiceStatus.DRAFT
                    || invoice.getStatus() == Invoice.InvoiceStatus.CANCELLED
                    || invoice.getStatus() == Invoice.InvoiceStatus.PAID) {
                continue;
            }
            BigDecimal amountDue = invoice.getGrandTotal().subtract(invoice.getAmountPaid()).max(ZERO);
            if (amountDue.signum() <= 0) {
                continue;
            }
            long daysOverdue = java.time.temporal.ChronoUnit.DAYS.between(invoice.getDueDate(), asOf);
            String bucket = daysOverdue <= 30 ? "0-30"
                    : daysOverdue <= 60 ? "31-60"
                    : daysOverdue <= 90 ? "61-90" : "90+";
            buckets.put(bucket, buckets.get(bucket).add(amountDue));
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("invoiceNumber", invoice.getInvoiceNumber());
            row.put("clientName", invoice.getClient().getName());
            row.put("dueDate", invoice.getDueDate());
            row.put("daysOverdue", daysOverdue);
            row.put("amountDue", amountDue);
            row.put("bucket", bucket);
            rows.add(row);
        }
        rows.sort(Comparator.comparingLong((Map<String, Object> row) -> (Long) row.get("daysOverdue")).reversed());
        BigDecimal total = buckets.values().stream().reduce(ZERO, BigDecimal::add);
        return new FinancialReportResponse(
                ReportType.AGING_REPORT,
                LocalDateTime.now(),
                rows,
                linkedTotals("0-30", buckets.get("0-30"), "31-60", buckets.get("31-60"),
                        "61-90", buckets.get("61-90"), "90+", buckets.get("90+"), "totalOutstanding", total));
    }

    private boolean isSettledOriginalPayment(Payment payment) {
        return payment.getOriginalPayment() == null
                && !payment.isAnomaly()
                && (payment.getStatus() == Payment.PaymentStatus.COMPLETED
                        || payment.getStatus() == Payment.PaymentStatus.PARTIAL
                        || payment.getStatus() == Payment.PaymentStatus.REFUNDED);
    }

    private Map<String, BigDecimal> linkedTotals(Object... values) {
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        for (int i = 0; i < values.length; i += 2) {
            totals.put((String) values[i], ((BigDecimal) values[i + 1]).setScale(4, RoundingMode.HALF_UP));
        }
        return totals;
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
        private BigDecimal taxCollected = ZERO;

        private TaxTotals(String label, BigDecimal rate) {
            this.label = label;
            this.rate = rate;
        }
    }
}
