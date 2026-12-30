
package com.logicore.olgax.intelligence.service;

import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.common.exception.ResourceNotFoundException;
import com.logicore.olgax.intelligence.dto.DashboardSummaryResponse;
import com.logicore.olgax.payment.entity.Expense;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.repository.ExpenseRepository;
import com.logicore.olgax.payment.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class DashboardService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private final UserRepository userRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final ExpenseRepository expenseRepository;
    private final ForecastingService forecastingService;

    public DashboardService(
            UserRepository userRepository,
            InvoiceRepository invoiceRepository,
            PaymentRepository paymentRepository,
            ExpenseRepository expenseRepository,
            ForecastingService forecastingService) {
        this.userRepository = userRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.expenseRepository = expenseRepository;
        this.forecastingService = forecastingService;
    }

    @Transactional
    public DashboardSummaryResponse summary(String email) {
        User actor = getActor(email);
        Long organizationId = actor.getOrganization().getId();
        String currency = actor.getOrganization().getCurrency();
        LocalDate today = LocalDate.now();
        YearMonth currentMonth = YearMonth.from(today);

        List<Payment> payments = paymentRepository
                .findAllByOrganizationIdOrderByPaymentDateDesc(organizationId)
                .stream()
                .filter(payment -> payment.getInvoice() != null
                        && Objects.equals(currency,
                                payment.getInvoice().documentDetails().getIssuedCurrency()))
                .toList();

        List<Expense> expenses = expenseRepository
                .findAllByOrganizationIdOrderByExpenseDateDesc(organizationId)
                .stream()
                .filter(expense -> expense.getPaidOn() != null
                        && Objects.equals(currency, expense.getCurrency()))
                .toList();

        List<Invoice> invoices = invoiceRepository
                .findAllByOrganizationIdOrderByIssueDateDesc(organizationId)
                .stream()
                .filter(invoice -> Objects.equals(currency,
                        invoice.documentDetails().getIssuedCurrency()))
                .toList();

        BigDecimal totalRevenue = settledNetRevenue(payments);
        BigDecimal currentRevenue = ZERO;

        Map<YearMonth, MonthlyValues> trends = new LinkedHashMap<>();
        for (int index = 5; index >= 0; index--) {
            trends.put(currentMonth.minusMonths(index), new MonthlyValues());
        }

        for (Payment payment : payments) {
            YearMonth month = YearMonth.from(payment.getPaymentDate());
            MonthlyValues values = trends.get(month);

            if (values == null) {
                continue;
            }

            if (isSettledOriginalPayment(payment)) {
                values.revenue = values.revenue.add(payment.getAmount());

                if (month.equals(currentMonth)) {
                    currentRevenue = currentRevenue.add(payment.getAmount());
                }
            } else if (payment.getOriginalPayment() != null
                    && payment.getStatus() == Payment.PaymentStatus.REFUNDED) {
                values.revenue = values.revenue.subtract(payment.getAmount());

                if (month.equals(currentMonth)) {
                    currentRevenue = currentRevenue.subtract(payment.getAmount());
                }
            }
        }

        BigDecimal monthlyExpenses = ZERO;

        for (Expense expense : expenses) {
            YearMonth month = YearMonth.from(expense.getPaidOn());
            MonthlyValues values = trends.get(month);

            if (values != null) {
                values.expense = values.expense.add(expense.getAmount());
            }

            if (month.equals(currentMonth)) {
                monthlyExpenses = monthlyExpenses.add(expense.getAmount());
            }
        }

        BigDecimal outstanding = ZERO;
        long overdueInvoiceCount = 0;
        BigDecimal overdueAmount = ZERO;

        List<DashboardSummaryResponse.RecentInvoice> recentInvoices = new ArrayList<>();

        for (Invoice invoice : invoices) {
            BigDecimal due = amountDue(invoice);

            if (isOpen(invoice)) {
                outstanding = outstanding.add(due);
            }

            if (isOverdue(invoice, today, due)) {
                overdueInvoiceCount++;
                overdueAmount = overdueAmount.add(due);
            }

            if (recentInvoices.size() < 5) {
                recentInvoices.add(new DashboardSummaryResponse.RecentInvoice(
                        invoice.getId(),
                        invoice.getInvoiceNumber(),
                        invoice.getClient().getName(),
                        invoice.getIssueDate(),
                        invoice.getDueDate(),
                        invoice.getStatus().name(),
                        due));
            }
        }

        List<DashboardSummaryResponse.MonthlyTrend> monthlyTrends = trends.entrySet()
                .stream()
                .map(item -> new DashboardSummaryResponse.MonthlyTrend(
                        item.getKey().toString(),
                        money(item.getValue().revenue),
                        money(item.getValue().expense)))
                .toList();

        BigDecimal projectedGrowth = projectedGrowth(
                actor.getOrganization(), payments, expenses);

        return new DashboardSummaryResponse(
                money(totalRevenue),
                money(outstanding),
                overdueInvoiceCount,
                money(overdueAmount),
                money(monthlyExpenses),
                money(currentRevenue.subtract(monthlyExpenses)),
                projectedGrowth,
                monthlyTrends,
                recentInvoices,
                forecastingService.insights(email));
    }

    private boolean isOverdue(Invoice invoice, LocalDate today, BigDecimal due) {
        return isOpen(invoice)
                && invoice.getDueDate() != null
                && invoice.getDueDate().isBefore(today)
                && due.compareTo(ZERO) > 0;
    }

    private BigDecimal projectedGrowth(
            com.logicore.olgax.auth.entity.Organization organization,
            List<Payment> payments,
            List<Expense> expenses) {

        var forecast = forecastingService.getForecastForOrganization(organization);
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(90);
        LocalDate end = today.minusDays(1);
        BigDecimal historicalNet = ZERO;

        for (Payment payment : payments) {
            LocalDate date = payment.getPaymentDate().toLocalDate();

            if (!date.isBefore(start) && !date.isAfter(end)) {
                if (isSettledOriginalPayment(payment)) {
                    historicalNet = historicalNet.add(payment.getAmount());
                } else if (payment.getOriginalPayment() != null
                        && payment.getStatus() == Payment.PaymentStatus.REFUNDED) {
                    historicalNet = historicalNet.subtract(payment.getAmount());
                }
            }
        }

        for (Expense expense : expenses) {
            if (!expense.getPaidOn().isBefore(start)
                    && !expense.getPaidOn().isAfter(end)) {
                historicalNet = historicalNet.subtract(expense.getAmount());
            }
        }

        BigDecimal projected = forecast.projectedNetCashFlow();

        if (historicalNet.signum() == 0) {
            return projected.signum() == 0
                    ? ZERO
                    : BigDecimal.valueOf(100).setScale(2, RoundingMode.HALF_UP);
        }

        return projected.subtract(historicalNet)
                .divide(historicalNet.abs(), 6, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal settledNetRevenue(List<Payment> payments) {
        BigDecimal total = ZERO;

        for (Payment payment : payments) {
            if (isSettledOriginalPayment(payment)) {
                total = total.add(payment.getAmount());
            } else if (payment.getOriginalPayment() != null
                    && payment.getStatus() == Payment.PaymentStatus.REFUNDED) {
                total = total.subtract(payment.getAmount());
            }
        }

        return total;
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
        return invoice.getGrandTotal()
                .subtract(invoice.getAmountPaid())
                .max(ZERO);
    }

    private BigDecimal money(BigDecimal amount) {
        return amount.setScale(4, RoundingMode.HALF_UP);
    }

    private User getActor(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User", "email", email));
    }

    private static class MonthlyValues {
        private BigDecimal revenue = ZERO;
        private BigDecimal expense = ZERO;
    }
}
