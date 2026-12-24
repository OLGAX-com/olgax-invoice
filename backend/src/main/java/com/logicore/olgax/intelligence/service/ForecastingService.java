package com.logicore.olgax.intelligence.service;

import com.logicore.olgax.common.security.BranchScope;
import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.OrganizationRepository;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.intelligence.dto.CashFlowForecastResponse;
import com.logicore.olgax.intelligence.dto.CashFlowProjectionDto;
import com.logicore.olgax.intelligence.entity.CashFlowForecast;
import com.logicore.olgax.intelligence.entity.FinancialSummaryCache;
import com.logicore.olgax.intelligence.repository.CashFlowForecastRepository;
import com.logicore.olgax.intelligence.repository.FinancialSummaryCacheRepository;
import com.logicore.olgax.payment.entity.Expense;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.repository.ExpenseRepository;
import com.logicore.olgax.payment.repository.PaymentRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Provides the forecasting service service for the Intelligence module.
 *
 * @author Olgax development team
 */
@Service
public class ForecastingService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final int HISTORICAL_WEEKS = 26;
    private static final int FORECAST_DAYS = 90;

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final ExpenseRepository expenseRepository;
    private final CashFlowForecastRepository forecastRepository;
    private final FinancialSummaryCacheRepository cacheRepository;

/**
 * Executes the forecasting service operation for this service.
 * @param userRepository input supplied for the operation
 * @param organizationRepository input supplied for the operation
 * @param invoiceRepository input supplied for the operation
 * @param paymentRepository input supplied for the operation
 * @param expenseRepository input supplied for the operation
 * @param forecastRepository input supplied for the operation
 * @param cacheRepository input supplied for the operation
 */
    public ForecastingService(
            UserRepository userRepository,
            OrganizationRepository organizationRepository,
            InvoiceRepository invoiceRepository,
            PaymentRepository paymentRepository,
            ExpenseRepository expenseRepository,
            CashFlowForecastRepository forecastRepository,
            FinancialSummaryCacheRepository cacheRepository) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.expenseRepository = expenseRepository;
        this.forecastRepository = forecastRepository;
        this.cacheRepository = cacheRepository;
    }

/**
 * Executes the refresh operation for this service.
 * @param email input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public CashFlowForecastResponse refresh(String email) {
        User actor = getActor(email);
        return refreshOrganization(actor.getOrganization(), !isBranchScoped());
    }

/**
 * Executes the get forecast operation for this service.
 * @param email input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public CashFlowForecastResponse getForecast(String email) {
        User actor = getActor(email);
        return getForecastForOrganization(actor.getOrganization());
    }

/**
 * Executes the get forecast for organization operation for this service.
 * @param organization input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public CashFlowForecastResponse getForecastForOrganization(Organization organization) {
        if (isBranchScoped()) {
            return refreshOrganization(organization, false);
        }
        Long organizationId = organization.getId();
        LocalDateTime latestRun = forecastRepository.findLatestRunDate(organizationId).orElse(null);
        if (latestRun == null || !latestRun.toLocalDate().equals(LocalDate.now())) {
            return refreshOrganization(organization, true);
        }
        List<CashFlowForecast> forecasts =
                forecastRepository.findAllByOrganizationIdAndForecastRunDateOrderByTargetDateAsc(
                        organizationId, latestRun);
        List<CashFlowProjectionDto> projections = forecasts.stream()
                .map(forecast -> new CashFlowProjectionDto(
                        forecast.getTargetDate(),
                        forecast.getProjectedInflow(),
                        forecast.getProjectedOutflow(),
                        forecast.getConfidenceLower(),
                        forecast.getConfidenceUpper()))
                .toList();
        List<String> anomalies = detectAnomalies(organization);
        BigDecimal net = projections.stream()
                .map(item -> item.projectedInflow().subtract(item.projectedOutflow()))
                .reduce(ZERO, BigDecimal::add);
        return new CashFlowForecastResponse(latestRun, projections, anomalies, money(net));
    }

/**
 * Executes the nightly sync operation for this service.
 */
    @Scheduled(cron = "0 0 2 * * *")
    @Transactional
    public void nightlySync() {
        for (Organization organization : organizationRepository.findAll()) {
            refreshOrganization(organization, true);
        }
    }

/**
 * Executes the insights operation for this service.
 * @param email input supplied for the operation
 * @return the operation result
 */
    @Transactional
    public List<String> insights(String email) {
        User actor = getActor(email);
        Organization organization = actor.getOrganization();
        List<String> insights = new ArrayList<>(detectAnomalies(organization));
        CashFlowForecastResponse forecast = getForecast(email);
        BigDecimal recentNet = netActuals(
                organization, LocalDate.now().minusDays(90), LocalDate.now().minusDays(1));
        if (forecast.projectedNetCashFlow().compareTo(ZERO) > 0) {
            insights.add("Projected net cash flow over the next 90 days is "
                    + forecast.projectedNetCashFlow().setScale(2, RoundingMode.HALF_UP).toPlainString()
                    + ", compared with " + recentNet.setScale(2, RoundingMode.HALF_UP).toPlainString()
                    + " over the previous 90 days.");
        } else if (forecast.projections().isEmpty()) {
            insights.add("There is not enough payment and expense history to build a reliable cash-flow projection.");
        } else {
            insights.add("The current 90-day projection indicates cash outflow may exceed expected inflows.");
        }
        BigDecimal receivables = invoicesInCurrency(organization)
                .stream()
                .filter(ForecastingService::isOpen)
                .map(ForecastingService::amountDue)
                .reduce(ZERO, BigDecimal::add);
        if (receivables.signum() > 0) {
            insights.add("Open invoices represent " + receivables.setScale(2, RoundingMode.HALF_UP).toPlainString()
                    + " in outstanding receivables.");
        }
        return insights.stream().distinct().limit(5).toList();
    }

    private boolean isBranchScoped() {
        BranchScope scope = BranchScope.current();
        return scope != null && (scope.selectedBranchId() != null || scope.staffUserId() != 0L);
    }

    private CashFlowForecastResponse refreshOrganization(Organization organization, boolean persist) {
        Long organizationId = organization.getId();
        LocalDate today = LocalDate.now();
        LocalDate weekEnd = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate historyStart = weekEnd.minusWeeks(HISTORICAL_WEEKS);
        double[] weeklyRevenue = new double[HISTORICAL_WEEKS];
        double[] weeklyExpense = new double[HISTORICAL_WEEKS];

        for (Payment payment : paymentsInCurrency(organization)) {
            if (!isSettledOriginalPayment(payment)) {
                continue;
            }
            LocalDate paymentDate = payment.getPaymentDate().toLocalDate();
            if (paymentDate.isBefore(historyStart) || !paymentDate.isBefore(weekEnd)) {
                continue;
            }
            int week = (int) (java.time.temporal.ChronoUnit.DAYS.between(historyStart, paymentDate) / 7);
            if (week >= 0 && week < weeklyRevenue.length) {
                weeklyRevenue[week] += payment.getAmount().doubleValue();
            }
        }

        for (Expense expense : paidExpensesInCurrency(organization)) {
            LocalDate expenseDate = expense.getPaidOn();
            if (expenseDate.isBefore(historyStart) || !expenseDate.isBefore(weekEnd)) {
                continue;
            }
            int week = (int) (java.time.temporal.ChronoUnit.DAYS.between(historyStart, expenseDate) / 7);
            if (week >= 0 && week < weeklyExpense.length) {
                weeklyExpense[week] += expense.getAmount().doubleValue();
            }
        }

        double[] refundOutflows = new double[HISTORICAL_WEEKS];
        for (Payment payment : paymentsInCurrency(organization)) {
            if (payment.getOriginalPayment() == null
                    || payment.getStatus() != Payment.PaymentStatus.REFUNDED) {
                continue;
            }
            LocalDate refundDate = payment.getPaymentDate().toLocalDate();
            if (refundDate.isBefore(historyStart) || !refundDate.isBefore(weekEnd)) {
                continue;
            }
            int week = (int) (java.time.temporal.ChronoUnit.DAYS.between(historyStart, refundDate) / 7);
            if (week >= 0 && week < refundOutflows.length) {
                refundOutflows[week] += payment.getAmount().doubleValue();
            }
        }
        for (int i = 0; i < weeklyExpense.length; i++) {
            weeklyExpense[i] += refundOutflows[i];
        }

        double[] revenueModel = Arrays.copyOfRange(weeklyRevenue, HISTORICAL_WEEKS - 12, HISTORICAL_WEEKS);
        double[] expenseModel = Arrays.copyOfRange(weeklyExpense, HISTORICAL_WEEKS - 12, HISTORICAL_WEEKS);
        Regression revenue = regression(revenueModel);
        Regression expense = regression(expenseModel);
        List<String> anomalies = detectAnomalies(weeklyRevenue, weeklyExpense, weekEnd.minusWeeks(1));
        LocalDateTime runDate = LocalDateTime.now();
        List<CashFlowForecast> rows = new ArrayList<>();
        BigDecimal projectedNet = ZERO;
        List<Invoice> invoices = invoicesInCurrency(organization);

        for (int index = 0; index * 7 < FORECAST_DAYS; index++) {
            LocalDate periodStart = today.plusDays((long) index * 7);
            LocalDate periodEnd = today.plusDays(Math.min((long) (index + 1) * 7, FORECAST_DAYS) - 1);
            double dayScale = (java.time.temporal.ChronoUnit.DAYS.between(periodStart, periodEnd) + 1) / 7.0;
            double baselineRevenue = Math.max(0, revenue.predict(revenueModel.length - 1 + index + 1));
            double baselineExpense = Math.max(0, expense.predict(expenseModel.length - 1 + index + 1));
            BigDecimal scheduledInvoices = invoices.stream()
                    .filter(ForecastingService::isOpen)
                    .filter(invoice -> !invoice.getDueDate().isBefore(periodStart)
                            && !invoice.getDueDate().isAfter(periodEnd))
                    .map(ForecastingService::amountDue)
                    .reduce(ZERO, BigDecimal::add);
            BigDecimal projectedInflow = money(BigDecimal.valueOf(baselineRevenue * dayScale))
                    .add(scheduledInvoices);
            BigDecimal projectedOutflow = money(BigDecimal.valueOf(baselineExpense * dayScale));
            double interval = 1.96 * Math.hypot(revenue.standardError, expense.standardError)
                    * Math.sqrt(index + 1) * dayScale;
            BigDecimal projectedPeriodNet = projectedInflow.subtract(projectedOutflow);
            rows.add(CashFlowForecast.create(
                    organization,
                    runDate,
                    periodEnd,
                    projectedInflow,
                    projectedOutflow,
                    money(projectedPeriodNet.subtract(BigDecimal.valueOf(interval))),
                    money(projectedPeriodNet.add(BigDecimal.valueOf(interval)))));
            projectedNet = projectedNet.add(projectedPeriodNet);
        }

        if (persist) {
            forecastRepository.deleteAllByOrganizationId(organizationId);
            forecastRepository.saveAll(rows);
            BigDecimal revenueToday = actualPayments(organization, today, today);
            BigDecimal expenseToday = actualExpenses(organization, today, today);
            FinancialSummaryCache cache = cacheRepository
                    .findFirstByOrganizationIdAndCalculatedDateOrderByIdDesc(organizationId, today)
                    .orElseGet(() -> FinancialSummaryCache.create(
                            organization, today, ZERO, ZERO, ""));
            cache.setDailyRevenue(revenueToday);
            cache.setDailyExpense(expenseToday);
            cache.setAiInsightSummary(buildInsightSummary(anomalies, projectedNet));
            cacheRepository.save(cache);
        }

        List<CashFlowProjectionDto> projections = rows.stream()
                .map(row -> new CashFlowProjectionDto(
                        row.getTargetDate(),
                        row.getProjectedInflow(),
                        row.getProjectedOutflow(),
                        row.getConfidenceLower(),
                        row.getConfidenceUpper()))
                .toList();
        return new CashFlowForecastResponse(runDate, projections, anomalies, money(projectedNet));
    }

    private List<String> detectAnomalies(Organization organization) {
        LocalDate weekEnd = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate historyStart = weekEnd.minusWeeks(HISTORICAL_WEEKS);
        double[] revenue = new double[HISTORICAL_WEEKS];
        double[] expense = new double[HISTORICAL_WEEKS];
        for (Payment payment : paymentsInCurrency(organization)) {
            if (isSettledOriginalPayment(payment)) {
                addToWeek(revenue, historyStart, weekEnd, payment.getPaymentDate().toLocalDate(),
                        payment.getAmount().doubleValue());
            }
            if (payment.getOriginalPayment() != null && payment.getStatus() == Payment.PaymentStatus.REFUNDED) {
                addToWeek(expense, historyStart, weekEnd, payment.getPaymentDate().toLocalDate(),
                        payment.getAmount().doubleValue());
            }
        }
        for (Expense item : paidExpensesInCurrency(organization)) {
            addToWeek(expense, historyStart, weekEnd, item.getPaidOn(), item.getAmount().doubleValue());
        }
        return detectAnomalies(revenue, expense, weekEnd.minusWeeks(1));
    }

    private List<String> detectAnomalies(double[] revenue, double[] expense, LocalDate latestWeek) {
        List<String> results = new ArrayList<>();
        int current = revenue.length - 1;
        if (current < 12) {
            return results;
        }
        addAnomaly(results, "Revenue", revenue, current, latestWeek);
        addAnomaly(results, "Expenses", expense, current, latestWeek);
        return results;
    }

    private void addAnomaly(List<String> results, String label, double[] values, int current, LocalDate weekStart) {
        int baselineStart = Math.max(0, current - 12);
        double mean = Arrays.stream(Arrays.copyOfRange(values, baselineStart, current)).average().orElse(0);
        double variance = 0;
        int count = current - baselineStart;
        for (int i = baselineStart; i < current; i++) {
            variance += Math.pow(values[i] - mean, 2);
        }
        double standardDeviation = count > 1 ? Math.sqrt(variance / (count - 1)) : 0;
        double deviation = Math.abs(values[current] - mean);
        boolean unusual = standardDeviation > 0
                ? deviation >= 2 * standardDeviation
                : deviation >= Math.max(50, mean * 0.5);
        if (unusual && deviation > 0) {
            String direction = values[current] > mean ? "above" : "below";
            results.add(label + " for the week of " + weekStart
                    + " is unusually " + direction + " its recent 12-week average.");
        }
    }

    private Regression regression(double[] values) {
        int size = values.length;
        double mean = Arrays.stream(values).average().orElse(0);
        if (size < 2) {
            return new Regression(mean, 0, 0);
        }
        double sumX = 0;
        double sumY = 0;
        double sumXX = 0;
        double sumXY = 0;
        for (int index = 0; index < size; index++) {
            sumX += index;
            sumY += values[index];
            sumXX += (double) index * index;
            sumXY += index * values[index];
        }
        double denominator = size * sumXX - sumX * sumX;
        double slope = denominator == 0 ? 0 : (size * sumXY - sumX * sumY) / denominator;
        double intercept = (sumY - slope * sumX) / size;
        double squaredResiduals = 0;
        for (int index = 0; index < size; index++) {
            squaredResiduals += Math.pow(values[index] - (intercept + slope * index), 2);
        }
        double standardError = Math.sqrt(squaredResiduals / Math.max(1, size - 2));
        return new Regression(intercept, slope, standardError);
    }

    private void addToWeek(double[] values, LocalDate start, LocalDate end, LocalDate date, double amount) {
        if (date.isBefore(start) || !date.isBefore(end)) {
            return;
        }
        int week = (int) (java.time.temporal.ChronoUnit.DAYS.between(start, date) / 7);
        if (week >= 0 && week < values.length) {
            values[week] += amount;
        }
    }

    private List<Payment> paymentsInCurrency(Organization organization) {
        return paymentRepository.findAllByOrganizationIdOrderByPaymentDateDesc(organization.getId()).stream()
                .filter(payment -> payment.getInvoice() != null && Objects.equals(organization.getCurrency(),
                        payment.getInvoice().documentDetails().getIssuedCurrency()))
                .toList();
    }

    private List<Expense> paidExpensesInCurrency(Organization organization) {
        return expenseRepository.findAllByOrganizationIdOrderByExpenseDateDesc(organization.getId()).stream()
                .filter(expense -> expense.getPaidOn() != null && Objects.equals(organization.getCurrency(), expense.getCurrency()))
                .toList();
    }

    private List<Invoice> invoicesInCurrency(Organization organization) {
        return invoiceRepository.findAllByOrganizationIdOrderByIssueDateDesc(organization.getId()).stream()
                .filter(invoice -> Objects.equals(organization.getCurrency(), invoice.documentDetails().getIssuedCurrency()))
                .toList();
    }

    private BigDecimal actualPayments(Organization organization, LocalDate from, LocalDate to) {
        return paymentsInCurrency(organization).stream()
                .filter(this::isSettledOriginalPayment)
                .filter(payment -> {
                    LocalDate date = payment.getPaymentDate().toLocalDate();
                    return !date.isBefore(from) && !date.isAfter(to);
                })
                .map(Payment::getAmount)
                .reduce(ZERO, BigDecimal::add);
    }

    private BigDecimal actualExpenses(Organization organization, LocalDate from, LocalDate to) {
        return expenseRepository.findAllByOrganizationIdAndPaidOnBetweenOrderByPaidOnDesc(
                        organization.getId(), from, to).stream()
                .filter(expense -> Objects.equals(organization.getCurrency(), expense.getCurrency()))
                .map(Expense::getAmount).reduce(ZERO, BigDecimal::add);
    }

    private BigDecimal netActuals(Organization organization, LocalDate from, LocalDate to) {
        BigDecimal inflow = actualPayments(organization, from, to);
        BigDecimal expenses = actualExpenses(organization, from, to);
        BigDecimal refunds = paymentsInCurrency(organization)
                .stream()
                .filter(payment -> payment.getOriginalPayment() != null
                        && payment.getStatus() == Payment.PaymentStatus.REFUNDED)
                .filter(payment -> {
                    LocalDate date = payment.getPaymentDate().toLocalDate();
                    return !date.isBefore(from) && !date.isAfter(to);
                })
                .map(Payment::getAmount)
                .reduce(ZERO, BigDecimal::add);
        return inflow.subtract(expenses).subtract(refunds);
    }

    private String buildInsightSummary(List<String> anomalies, BigDecimal projectedNet) {
        List<String> all = new ArrayList<>(anomalies);
        all.add("The modeled 90-day net cash flow is "
                + projectedNet.setScale(2, RoundingMode.HALF_UP).toPlainString() + ".");
        return String.join(" ", all);
    }

    private boolean isSettledOriginalPayment(Payment payment) {
        return payment.getOriginalPayment() == null
                && !payment.isAnomaly()
                && (payment.getStatus() == Payment.PaymentStatus.COMPLETED
                        || payment.getStatus() == Payment.PaymentStatus.PARTIAL
                        || payment.getStatus() == Payment.PaymentStatus.REFUNDED);
    }

    private static boolean isOpen(Invoice invoice) {
        return invoice.getStatus() != Invoice.InvoiceStatus.DRAFT
                && invoice.getStatus() != Invoice.InvoiceStatus.CANCELLED
                && invoice.getStatus() != Invoice.InvoiceStatus.PAID;
    }

    private static BigDecimal amountDue(Invoice invoice) {
        return invoice.getGrandTotal().subtract(invoice.getAmountPaid()).max(ZERO);
    }

    private BigDecimal money(BigDecimal amount) {
        return amount.setScale(4, RoundingMode.HALF_UP);
    }

    private User getActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", email));
    }

    private record Regression(double intercept, double slope, double standardError) {
        double predict(int x) {
            return intercept + slope * x;
        }
    }
}
