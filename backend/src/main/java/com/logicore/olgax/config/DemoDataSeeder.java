package com.logicore.olgax.config;

import com.logicore.olgax.auth.entity.Organization;
import com.logicore.olgax.auth.entity.RoleType;
import com.logicore.olgax.auth.entity.TrustedDevice;
import com.logicore.olgax.auth.entity.User;
import com.logicore.olgax.auth.repository.OrganizationRepository;
import com.logicore.olgax.auth.repository.TrustedDeviceRepository;
import com.logicore.olgax.auth.repository.UserRepository;
import com.logicore.olgax.billing.entity.Client;
import com.logicore.olgax.billing.entity.Discount;
import com.logicore.olgax.billing.entity.Invoice;
import com.logicore.olgax.billing.entity.InvoiceIssueSnapshot;
import com.logicore.olgax.billing.entity.InvoiceItem;
import com.logicore.olgax.billing.entity.PricingItem;
import com.logicore.olgax.billing.entity.Quotation;
import com.logicore.olgax.billing.entity.QuotationItem;
import com.logicore.olgax.billing.entity.Tax;
import com.logicore.olgax.billing.repository.ClientRepository;
import com.logicore.olgax.billing.repository.DiscountRepository;
import com.logicore.olgax.billing.repository.InvoiceRepository;
import com.logicore.olgax.billing.repository.PricingItemRepository;
import com.logicore.olgax.billing.repository.QuotationRepository;
import com.logicore.olgax.billing.repository.TaxRepository;
import com.logicore.olgax.intelligence.entity.NotificationAlert;
import com.logicore.olgax.intelligence.repository.NotificationAlertRepository;
import com.logicore.olgax.payment.entity.Expense;
import com.logicore.olgax.payment.entity.Payment;
import com.logicore.olgax.payment.repository.ExpenseRepository;
import com.logicore.olgax.payment.repository.PaymentRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Spring security configuration component for Demo Data Seeder that governs JWT or protected API access.
 *
 * <p>Module context: Authentication, Security, Multi-Branch, Invitations &amp; Organization Management.</p>
 *
 * @author Olgax development team
 */

@Component
@ConditionalOnProperty(name = "app.demo-seed.enabled", havingValue = "true", matchIfMissing = true)
public class DemoDataSeeder implements CommandLineRunner {

    private static final BigDecimal VAT_RATE = new BigDecimal("15.0000");

    private final OrganizationRepository organizationRepository;
    private final TrustedDeviceRepository trustedDeviceRepository;
    private final UserRepository userRepository;
    private final ClientRepository clientRepository;
    private final PricingItemRepository pricingItemRepository;
    private final DiscountRepository discountRepository;
    private final TaxRepository taxRepository;
    private final QuotationRepository quotationRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final ExpenseRepository expenseRepository;
    private final NotificationAlertRepository notificationAlertRepository;
    private final PasswordEncoder passwordEncoder;

    public DemoDataSeeder(
            OrganizationRepository organizationRepository,
            TrustedDeviceRepository trustedDeviceRepository,
            UserRepository userRepository,
            ClientRepository clientRepository,
            PricingItemRepository pricingItemRepository,
            DiscountRepository discountRepository,
            TaxRepository taxRepository,
            QuotationRepository quotationRepository,
            InvoiceRepository invoiceRepository,
            PaymentRepository paymentRepository,
            ExpenseRepository expenseRepository,
            NotificationAlertRepository notificationAlertRepository,
            PasswordEncoder passwordEncoder) {
        this.organizationRepository = organizationRepository;
        this.trustedDeviceRepository = trustedDeviceRepository;
        this.userRepository = userRepository;
        this.clientRepository = clientRepository;
        this.pricingItemRepository = pricingItemRepository;
        this.discountRepository = discountRepository;
        this.taxRepository = taxRepository;
        this.quotationRepository = quotationRepository;
        this.invoiceRepository = invoiceRepository;
        this.paymentRepository = paymentRepository;
        this.expenseRepository = expenseRepository;
        this.notificationAlertRepository = notificationAlertRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (organizationRepository.count() != 0) {
            verifyDemoAccounts();
            return;
        }

        LocalDate today = LocalDate.now();
        Organization organization = Organization.create(
                "LogiCore Solutions Pvt Ltd",
                "admin@olgax.com",
                "+1-555-0100",
                "USD");
        organization.setAddress("1200 Market Street, San Francisco, CA");
        organization.setTaxId("LC-2048-015");
        organization.setBankDetails("Demo account · First National Bank · Account ending 2048");
        organization.setTimezone("UTC");
        organization = organizationRepository.save(organization);

        User admin = userRepository.save(User.create(
                organization, "LogiCore Administrator", "admin@olgax.com",
                passwordEncoder.encode("Admin@123"), "+1-555-0101", RoleType.ADMIN));
        User portalUser = userRepository.save(User.create(
                organization, "Acme Accounts Payable", "client@acme.com",
                passwordEncoder.encode("Client@123"), "+1-555-0103", RoleType.CLIENT));
        admin.setEmailVerified(true);
        portalUser.setEmailVerified(true);
        trustedDeviceRepository.saveAll(List.of(
                TrustedDevice.create(admin, "olgax-demo-admin", "Olgax demo browser", null, null),
                TrustedDevice.create(portalUser, "olgax-demo-client", "Olgax demo browser", null, null)));

        Client acme = clientRepository.save(Client.create(
                organization, "Acme Corp", "client@acme.com", "+1-555-0110",
                "500 Mission Street, San Francisco, CA", "ACME-1001"));
        acme.setPortalUser(portalUser);
        acme = clientRepository.save(acme);
        Client northwind = clientRepository.save(Client.create(
                organization, "Northwind Traders", "ap@northwind.example", "+1-555-0111",
                "45 Harbor Way, Seattle, WA", "NW-2002"));
        Client fabrikam = clientRepository.save(Client.create(
                organization, "Fabrikam Design Group", "finance@fabrikam.example", "+1-555-0112",
                "88 Congress Avenue, Austin, TX", "FD-3003"));

        List<PricingItem> items = pricingItemRepository.saveAll(List.of(
                PricingItem.create(organization, "Business consulting", "Strategy and operations consulting", bd("150.00"), "hour"),
                PricingItem.create(organization, "Implementation services", "System implementation and configuration", bd("200.00"), "hour"),
                PricingItem.create(organization, "Monthly support", "Managed support and maintenance", bd("650.00"), "month"),
                PricingItem.create(organization, "Data migration", "Data preparation and migration services", bd("900.00"), "project")));
        PricingItem consulting = items.get(0);
        PricingItem implementation = items.get(1);
        PricingItem support = items.get(2);
        PricingItem migration = items.get(3);

        discountRepository.saveAll(List.of(
                Discount.create(organization, "New client 10% discount", Discount.DiscountType.PERCENTAGE,
                        bd("10.00"), bd("500.00"), null, today.minusDays(90), today.plusDays(90)),
                Discount.create(organization, "Project volume credit", Discount.DiscountType.FLAT,
                        bd("50.00"), bd("1000.00"), 5, today.minusDays(60), today.plusDays(120))));
        Tax tax = taxRepository.save(Tax.create(organization, "VAT", VAT_RATE, true));

        Quotation onboarding = createQuotation(
                organization, acme, "QUO-DEMO-001", today.minusDays(18), today.plusDays(12),
                Quotation.QuotationStatus.SENT, implementation, 3, bd("200.00"), tax);
        Quotation dataProject = createQuotation(
                organization, northwind, "QUO-DEMO-002", today.minusDays(42), today.plusDays(18),
                Quotation.QuotationStatus.ACCEPTED, migration, 1, bd("900.00"), tax);
        quotationRepository.saveAll(List.of(onboarding, dataProject));

        Invoice paid = createInvoice(
                organization, acme, "INV-DEMO-001", today.minusDays(82), today.minusDays(52),
                Invoice.InvoiceStatus.PAID, consulting, 10, bd("150.00"), ZERO, tax,
                "Quarterly operations consulting");
        paid.setAmountPaid(paid.getGrandTotal());
        Invoice partiallyPaid = createInvoice(
                organization, acme, "INV-DEMO-002", today.minusDays(56), today.minusDays(26),
                Invoice.InvoiceStatus.PARTIALLY_PAID, implementation, 4, bd("200.00"), bd("80.00"), tax,
                "Implementation milestone 1 of 2");
        partiallyPaid.setAmountPaid(bd("500.00"));
        Invoice sent = createInvoice(
                organization, acme, "INV-DEMO-003", today.minusDays(24), today.plusDays(6),
                Invoice.InvoiceStatus.SENT, support, 1, bd("650.00"), ZERO, tax,
                "Managed support subscription");
        Invoice overdue = createInvoice(
                organization, northwind, "INV-DEMO-004", today.minusDays(58), today.minusDays(28),
                Invoice.InvoiceStatus.OVERDUE, migration, 2, bd("1000.00"), bd("100.00"), tax,
                "Historical data migration delivery");
        Invoice draft = createInvoice(
                organization, fabrikam, "INV-DEMO-005", today.minusDays(5), today.plusDays(25),
                Invoice.InvoiceStatus.DRAFT, consulting, 2, bd("150.00"), ZERO, tax,
                "Design review and recommendations");
        invoiceRepository.saveAll(List.of(paid, partiallyPaid, sent, overdue, draft));

        paymentRepository.saveAll(List.of(
                payment(organization, paid, bd("1725.0000"), Payment.PaymentStatus.COMPLETED,
                        Payment.PaymentMethod.BANK_TRANSFER, "DEMO-PAY-001", today.minusDays(50), false, null),
                payment(organization, partiallyPaid, bd("300.00"), Payment.PaymentStatus.PARTIAL,
                        Payment.PaymentMethod.STRIPE, "DEMO-PAY-002", today.minusDays(20), false, null),
                payment(organization, partiallyPaid, bd("200.00"), Payment.PaymentStatus.PARTIAL,
                        Payment.PaymentMethod.BANK_TRANSFER, "DEMO-PAY-003", today.minusDays(8), false, null),
                payment(organization, sent, bd("900.00"), Payment.PaymentStatus.PENDING,
                        Payment.PaymentMethod.PAYPAL, "DEMO-PAY-004", today.minusDays(2), true,
                        "Amount exceeds the invoice's remaining balance; approval required")));

        expenseRepository.saveAll(List.of(
                expense(organization, "Cloud Harbor", bd("420.00"), today.minusDays(70), "Software", false,
                        bd("0.9600"), "Cloud infrastructure subscription"),
                expense(organization, "Metro Travel", bd("185.50"), today.minusDays(48), "Travel", false,
                        bd("0.9300"), "Client site visit"),
                expense(organization, "City Utilities", bd("312.20"), today.minusDays(31), "Utilities", false,
                        bd("0.9100"), "Monthly utilities"),
                expense(organization, "Office Depot", bd("146.75"), today.minusDays(12), "Office Supplies", true,
                        bd("0.5800"), "Receipt requires manual OCR review"),
                expense(organization, "Team Table", bd("98.40"), today.minusDays(4), "Meals", false,
                        bd("0.8900"), "Project team meal")));

        notificationAlertRepository.saveAll(List.of(
                NotificationAlert.create(
                        organization, admin, null, NotificationAlert.AlertType.ANOMALY_ALERT,
                        "Payment anomaly requires review",
                        "DEMO-PAY-004 is held because it exceeds the remaining amount on INV-DEMO-003."),
                NotificationAlert.create(
                        organization, null, acme, NotificationAlert.AlertType.PAYMENT_REMINDER,
                        "Upcoming invoice payment",
                        "INV-DEMO-003 is due " + sent.getDueDate() + " with an outstanding balance of "
                                + sent.getGrandTotal().toPlainString() + " USD."),
                NotificationAlert.create(
                        organization, admin, null, NotificationAlert.AlertType.SECURITY_ALERT,
                        "Demo security workspace ready",
                        "Sample users and organization-scoped records are available for the demonstration.")));
    }

    private void verifyDemoAccounts() {
        List.of("admin@olgax.com", "client@acme.com")
                .forEach(email -> userRepository.findByEmailIgnoreCase(email).ifPresent(user -> {
                    if (!user.isEmailVerified()) {
                        user.setEmailVerified(true);
                    }
                }));
    }

    private Quotation createQuotation(
            Organization organization,
            Client client,
            String number,
            LocalDate issueDate,
            LocalDate validUntil,
            Quotation.QuotationStatus status,
            PricingItem item,
            int quantity,
            BigDecimal price,
            Tax tax) {
        BigDecimal subtotal = price.multiply(BigDecimal.valueOf(quantity));
        BigDecimal taxTotal = calculateTax(subtotal, ZERO);
        Quotation quotation = Quotation.create(organization, client, number, issueDate, validUntil);
        quotation.setStatus(status);
        quotation.setSubtotal(subtotal);
        quotation.setDiscountTotal(ZERO);
        quotation.setTaxLabel(tax.getName());
        quotation.setTaxRate(tax.getRate());
        quotation.setTaxTotal(taxTotal);
        quotation.setGrandTotal(subtotal.add(taxTotal));
        quotation.setNotes("Demo quotation for " + client.getName());
        quotation.getItems().add(QuotationItem.create(
                quotation, item, item.getName(), quantity, price));
        return quotation;
    }

    private Invoice createInvoice(
            Organization organization,
            Client client,
            String number,
            LocalDate issueDate,
            LocalDate dueDate,
            Invoice.InvoiceStatus status,
            PricingItem item,
            int quantity,
            BigDecimal price,
            BigDecimal discount,
            Tax tax,
            String notes) {
        BigDecimal subtotal = price.multiply(BigDecimal.valueOf(quantity));
        BigDecimal taxTotal = calculateTax(subtotal, discount);
        Invoice invoice = Invoice.create(organization, client, number, issueDate, dueDate);
        invoice.setStatus(status);
        if (status != Invoice.InvoiceStatus.DRAFT && status != Invoice.InvoiceStatus.CANCELLED) {
            invoice.setIssueSnapshot(InvoiceIssueSnapshot.capture(invoice));
            invoice.setIssuedAt(issueDate.atStartOfDay());
            if (client.getPortalUser() != null) {
                invoice.setPublishedAt(invoice.getIssuedAt());
            }
        }
        invoice.setSubtotal(subtotal);
        invoice.setDiscountTotal(discount);
        invoice.setDiscountLabel(discount.signum() > 0 ? "Demo project discount" : null);
        invoice.setTaxLabel(tax.getName());
        invoice.setTaxRate(tax.getRate());
        invoice.setTaxTotal(taxTotal);
        invoice.setGrandTotal(subtotal.subtract(discount).add(taxTotal));
        invoice.setNotes(notes);
        invoice.getItems().add(InvoiceItem.create(invoice, item, item.getName(), quantity, price));
        return invoice;
    }

    private BigDecimal calculateTax(BigDecimal subtotal, BigDecimal discount) {
        return subtotal.subtract(discount).multiply(VAT_RATE)
                .divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP);
    }

    private Payment payment(
            Organization organization,
            Invoice invoice,
            BigDecimal amount,
            Payment.PaymentStatus status,
            Payment.PaymentMethod method,
            String reference,
            LocalDate date,
            boolean anomaly,
            String anomalyReason) {
        Payment payment = Payment.create(organization, invoice, amount, method);
        payment.setStatus(status);
        payment.setGatewayReference(reference);
        payment.setPaymentDate(LocalDateTime.of(date, LocalTime.of(11, 0)));
        payment.setAnomaly(anomaly);
        payment.setAnomalyReason(anomalyReason);
        payment.setNotes(anomaly ? "Seeded payment anomaly for review" : "Demo payment record");
        return payment;
    }

    private Expense expense(
            Organization organization,
            String vendor,
            BigDecimal amount,
            LocalDate date,
            String category,
            boolean requiresManualCheck,
            BigDecimal confidence,
            String notes) {
        Expense expense = Expense.create(organization);
        expense.setVendor(vendor);
        expense.setAmount(amount);
        expense.setExpenseDate(date);
        expense.setPaidOn(date);
        expense.setCategory(category);
        expense.setRequiresManualCheck(requiresManualCheck);
        expense.setOcrConfidenceScore(confidence);
        expense.setOcrRawText("Merchant: " + vendor + "\nTotal: " + amount.toPlainString() + "\nDate: " + date);
        expense.setNotes(notes);
        return expense;
    }

    private BigDecimal bd(String value) {
        return new BigDecimal(value);
    }

    private static final BigDecimal ZERO = BigDecimal.ZERO;
}
