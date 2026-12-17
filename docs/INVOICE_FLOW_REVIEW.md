# Invoice workflow review and recommended corrections

## Purpose and review scope

This is a static review of the current checkout against the IN2901 draft proposal and the additional requirement to support an individual, a single-location business, and a multi-branch organization. It is an implementation plan, not a claim that the proposed changes already exist. The review focused on the main authentication, billing, payments, expenses, reporting, portal, notification, and UI paths; it is not an exhaustive security audit or legal/accounting certification. No application flows or tests were executed for this review.

**Overall assessment:** The repository contains a useful organization-scoped prototype, including invoice creation, PDFs, payment records, expenses, reports, and a client portal. It is not yet a complete production-ready multi-branch invoicing system. The highest priorities are correct identity and access control, consistent invoice/payment state, and honest separation of simulated from real payments.

**Priority:** P0 = correctness/access blocker before real business use; P1 = needed to deliver the proposed workflows; P2 = business flexibility or later enhancement. Priorities assume the business wants real data and payments, rather than a classroom-only demo.

## Target operating model

1. **Individual:** create one organization and automatically create a default branch/location. The owner can invoice without configuring a branch or inviting staff.
2. **Single location:** use that same default branch; the owner may invite staff and manage access. Do not require multi-branch setup.
3. **Multiple branches:** one organization contains multiple branches. Authorized users can work in their assigned branch(es); authorized head-office users can see permitted consolidated data. A branch is an operating location, **not automatically a separate legal or tax entity**. If locations are separate legal entities, model separate organizations and explicitly design inter-organization access.
4. **Shared vs branch-owned data:** clients and catalog items can be organization-wide by default, while quotes, invoices, payments, expenses, and operational notifications carry an owning branch. Explicitly decide whether a customer is visible to every branch or only assigned branches; enforce that policy consistently, including search and reports.
5. **Identity and authorization:** one human identity may have organization membership(s) and branch assignment(s), with roles/permissions on those memberships. A client portal membership must identify the customer(s) and organization(s) the user can access; an email address alone must not grant access.

These are recommended defaults, not requirements established by the current code. Confirm legal entity boundaries, cross-branch client visibility, and permissions with the business before implementation.

## Proposal coverage at a glance

| Proposal area | Current evidence | Assessment |
| --- | --- | --- |
| User and organization | Registration, OTP, password reset, organization settings, fixed roles and audit endpoints: [AuthController](backend/src/main/java/com/logicore/olgax/auth/controller/AuthController.java), [OrganizationController](backend/src/main/java/com/logicore/olgax/auth/controller/OrganizationController.java) | Partial; branch membership, safe session lifecycle and finer authorization need work. |
| Clients, quotes, invoices | [ClientController](backend/src/main/java/com/logicore/olgax/billing/controller/ClientController.java), [QuotationController](backend/src/main/java/com/logicore/olgax/billing/controller/QuotationController.java), [InvoiceController](backend/src/main/java/com/logicore/olgax/billing/controller/InvoiceController.java) | Clients and invoice creation/PDF exist; quote CRUD and approval lifecycle are incomplete. |
| Payments and expenses | [PaymentService](backend/src/main/java/com/logicore/olgax/payment/service/PaymentService.java), [ExpenseService](backend/src/main/java/com/logicore/olgax/payment/service/ExpenseService.java) | Manual/partial payment and refund records, receipt upload and categories exist; online checkout is simulated, and refund records do not initiate a gateway refund. |
| Reports and portal | [ReportingService](backend/src/main/java/com/logicore/olgax/intelligence/service/ReportingService.java), [ClientPortalService](backend/src/main/java/com/logicore/olgax/intelligence/service/ClientPortalService.java), [NotificationService](backend/src/main/java/com/logicore/olgax/intelligence/service/NotificationService.java) | Reports, portal and in-app reminders exist, but correctness, delivery, branch scope, and portal publication need attention. |
| Architecture | [README](README.md), [backend dependencies](backend/pom.xml), [frontend dependencies](frontend/package.json) | Separate React/TypeScript frontend and Spring Boot REST backend exist. The repository uses MySQL rather than the proposal's suggested PostgreSQL; agree on this difference rather than treating the suggested stack as an automatic defect. |

## Detailed findings and corrections

### P0-1. Identity, access control, and sessions

**Current:** [AuthService.register](backend/src/main/java/com/logicore/olgax/auth/service/AuthService.java) creates ADMIN, STAFF, and CLIENT accounts for the registering person's email and also creates a client record. [UserRepository](backend/src/main/java/com/logicore/olgax/auth/repository/UserRepository.java) identifies accounts by email plus role, globally; [ClientService](backend/src/main/java/com/logicore/olgax/billing/service/ClientService.java) checks portal email/role globally. This limits the same person acting in the same role across organizations and makes normal onboarding create artificial accounts. [JwtAuthenticationFilter](backend/src/main/java/com/logicore/olgax/config/JwtAuthenticationFilter.java) uses the role in the token without reloading current user status or role. [AuthContext](frontend/src/context/AuthContext.tsx) logs out by clearing browser storage; [JwtService](backend/src/main/java/com/logicore/olgax/config/JwtService.java) generates refresh tokens, but the reviewed auth controller has no refresh or logout endpoint.

**Access issue:** [OrganizationController](backend/src/main/java/com/logicore/olgax/auth/controller/OrganizationController.java) has no method role restrictions on organization, user-list, or audit reads, and [OrganizationService](backend/src/main/java/com/logicore/olgax/auth/service/OrganizationService.java) resolves any authenticated actor for those reads. In particular, a CLIENT can reach those organization endpoints under the current global authenticated rule in [SecurityConfig](backend/src/main/java/com/logicore/olgax/config/SecurityConfig.java). Role changes can also leave existing token authorities stale until token expiry; email-and-role principal lookup can stop resolving after a role change.

**Correct flow:**
- Register one owner identity, verify email, create the organization and default branch. Invite staff or clients separately with expiring, single-use acceptance links; do not silently create staff/client identities for the owner.
- Authenticate by stable user ID, then resolve current organization membership, status, role and branch scope server-side. Design membership switching and client access explicitly; never rely on a UI-selected role or branch as authorization.
- Define and enforce a permission matrix on every endpoint, including organization details, user lists and audit logs. Suggested defaults: owner/admin administers the organization; branch manager operates assigned branches; staff operate only granted workflows; client sees only published records for their own linked customer(s). Restrict financial reports and refunds separately as the business requires.
- Implement session refresh, rotation/revocation, logout and invalidation on password reset, lockout, membership/role changes or removal. Re-check current authorization on requests, not only JWT claims.
- Fix the password-reset route mismatch: [ForgotPasswordPage](frontend/src/features/auth/pages/ForgotPasswordPage.tsx) calls `/auth/verify-reset-otp`, but [SecurityConfig](backend/src/main/java/com/logicore/olgax/config/SecurityConfig.java) does not include that route in its public allowlist. Verify the entire unauthenticated reset flow through HTTP, including a MANAGER if that role remains.

### P0-2. Invoice lifecycle and financial integrity

**Current:** [InvoiceService](backend/src/main/java/com/logicore/olgax/billing/service/InvoiceService.java) allows edits only in DRAFT, but sending a PARTIALLY_PAID invoice resets its status to SENT or OVERDUE and the email states the grand total rather than the remaining balance. Cancellation blocks PAID but allows PARTIALLY_PAID, while [PaymentService.refund](backend/src/main/java/com/logicore/olgax/payment/service/PaymentService.java) refuses refunds on cancelled invoices. The overdue job selects only SENT, not PARTIALLY_PAID. Manual payment anomaly checks reject PAID/CANCELLED but do not reject DRAFT ([PaymentAnomalyService](backend/src/main/java/com/logicore/olgax/payment/service/PaymentAnomalyService.java)).

**Correct flow:**
- Define a server-enforced transition table: draft -> issued/open -> paid or voided; represent payment progress and overdue status consistently, preferably as separate derived attributes so a partially paid invoice can also be overdue. Sending/resending must not undo payment progress. Explicitly support offline issue separately from email delivery if the business needs it.
- Only accept payments against issued, payable invoices. A reminder/resend uses `grand total - net payments` and clearly shows total, paid, and outstanding. Scheduled overdue evaluation must include partially paid balances and use the business timezone.
- Allow deletion only for drafts, subject to policy. For issued invoices, record a reason and use void/correction or credit-note workflows according to jurisdiction. Do not cancel an invoice with allocated payments without an explicit, auditable refund/unallocation/credit resolution; preserve history.
- Prevent duplicate issuance and races with database constraints, transactions/locking and idempotent commands. Email delivery should have an explicit queued/sent/failed record and retry policy; avoid sending an email inside a database transaction without a reliable outbox.
- Store issue-time snapshots of issuer/branch, client billing identity/address/tax details, currency, tax breakdown and terms. [InvoicePdfService](backend/src/main/java/com/logicore/olgax/billing/service/InvoicePdfService.java) currently reads current organization and client details, so later edits can change an old PDF. Use an immutable issued snapshot or stored document with a clear version policy.
- Configure invoice numbering by legal entity/branch as business rules and local law require; enforce uniqueness and concurrency at the database. Existing numbers are random UUID-based and organization-prefixed, not a configured branch sequence ([InvoiceService](backend/src/main/java/com/logicore/olgax/billing/service/InvoiceService.java)).

### P0-3. Payments, refunds and reconciliation

**Current:** [PaymentService.checkout](backend/src/main/java/com/logicore/olgax/payment/service/PaymentService.java) creates a pending record and a localhost test URL, not a provider session. Its webhook uses a custom HMAC payload, not a Stripe/PayPal provider event contract. [ClientPortalPage](frontend/src/features/intelligence/pages/ClientPortalPage.tsx) accurately labels this a test, but also presents a Pay online action. Refunds create a local refund record and reduce the invoice balance; no provider refund call is made.

**Correct flow:**
- Until a real integration exists, visibly restrict online checkout and gateway refunds to demo mode. For production, create a provider-hosted checkout with configured organization/branch merchant account, currency and amount; never claim money moved on redirect alone.
- Verify provider-specific webhook signatures against the raw request, process the provider's event ID idempotently, verify merchant, invoice, amount and currency, and record payment only after an authoritative success event. Handle duplicate/out-of-order events, failed/expired sessions, provider retries, reconciliation and concurrent payments.
- Separate offline payment recording from provider payments. Provide correct permissions, payment date, reference, receipt and audit trail; never allow total net allocations beyond outstanding unless an explicit credit/overpayment policy exists.
- For online refunds, request the provider refund and update financial records only as its verified status changes; support failed/pending refunds, partial refunds and reconciliation. For offline refunds, explicitly record who paid the money back and when. A refund alone does not necessarily reduce the invoice's taxable value: coordinate credits, tax and remaining debt with accounting policy.

### P1-1. Branch model and day-to-day navigation

**Current:** [Organization](backend/src/main/java/com/logicore/olgax/auth/entity/Organization.java) and [Invoice](backend/src/main/java/com/logicore/olgax/billing/entity/Invoice.java) have no branch relationship; repository searches found no branch model in backend Java. Services typically filter by organization only, for example [InvoiceService.list](backend/src/main/java/com/logicore/olgax/billing/service/InvoiceService.java), and [App](frontend/src/App.tsx) has no branch selection.

**Correct flow:**
- Add branch with organization ownership, active status, contact/address, timezone and optional operational defaults. Keep legal/tax identity at the correct entity level; do not assume each branch has its own tax registration. Support branch-specific overrides only where approved.
- Add branch memberships/permissions and branch references to branch-owned transactions. Client-supplied branch IDs are filters, not proof of access. Validate organization AND authorized branch for every get/list/create/update/delete, PDF, receipt, portal path, job and export; never trust a switched UI alone.
- On the UI, show a branch switcher only when useful, show active branch prominently on forms and lists, and offer consolidated reports only to authorized users. Default-branch individuals should see a simple workflow without branch administration.
- Provide branch closure without deleting history. For transfers/corrections define an audited process; avoid silently changing the historical branch of issued transactions.

### P1-2. Quotations and conversion

**Current:** [QuotationController](backend/src/main/java/com/logicore/olgax/billing/controller/QuotationController.java) exposes list, get, create and convert only; there are no update, delete, send, PDF or accept/reject endpoints. The statuses exist in [Quotation](backend/src/main/java/com/logicore/olgax/billing/entity/Quotation.java), but [QuotationService.convertToInvoice](backend/src/main/java/com/logicore/olgax/billing/service/QuotationService.java) does not require acceptance and can convert an unexpired draft. The [quotations UI](frontend/src/features/billing/pages/QuotationsPage.tsx) offers conversion rather than an acceptance flow.

**Correct flow:** Draft -> review/edit -> send/share -> accepted or rejected/expired -> convert an accepted, valid quote into one invoice draft. Capture who accepted, when and how, with an authorized manual-accept option if agreed. Require explicit permission and reason for any override, and decide whether expired quotes can be renewed. Add quote preview/PDF, controlled draft deletion, edit/versioning and an idempotent conversion protected against concurrent requests. Preserve quote prices, customer and branch snapshot in the converted invoice.

### P1-3. Portal publication and onboarding

**Current:** [ClientPortalService.dashboard](backend/src/main/java/com/logicore/olgax/intelligence/service/ClientPortalService.java) fetches all invoices for the linked client and returns them in the invoice list, although it excludes DRAFT/CANCELLED only from totals. Its PDF method checks customer ownership but not publication/status, so a client can retrieve their draft invoice PDF. [ClientService](backend/src/main/java/com/logicore/olgax/billing/service/ClientService.java) creates a portal account using a password supplied by staff and marks it verified.

**Correct flow:** Staff creates a client, optionally invites an appropriate contact, and the contact verifies and sets their own credential. Only published/issued documents for the linked customer are visible or downloadable; decide separately whether voided historical invoices remain visible and clearly marked. Support multiple client contacts and a person linked to more than one organization if required, without giving access by matching email. Scope checkout, notifications and assistant queries to the same customer and published-document policy. Provide downloadable receipts and show payment/refund progress accurately.

### P1-4. Tax, pricing and document amounts

**Current:** [BillingCalculationService](backend/src/main/java/com/logicore/olgax/billing/service/BillingCalculationService.java) applies one invoice-wide tax rule after discount, rounds to two decimal places, uses integer quantities, and takes catalog prices when an item is selected. [DiscountEngine](backend/src/main/java/com/logicore/olgax/billing/service/DiscountEngine.java) grants an early-payment discount from a request-time eligibility flag, before a payment actually occurs. Organization currency can be changed through [OrganizationService](backend/src/main/java/com/logicore/olgax/auth/service/OrganizationService.java), while invoice PDFs read the current organization currency.

**Correct flow:** Agree on taxable/exempt items, inclusive/exclusive pricing, discount ordering, rates, rounding and currencies for the target jurisdictions. Snapshot currency and applied tax/discount rules on issued documents; don't reinterpret past amounts after a settings change. Support fractional quantities where needed by service businesses. Model early-payment terms as conditional and apply an adjustment only on qualifying settlement (or disable that option until implemented), with tax treatment reviewed locally. Define zero-total invoice closure and credit-note behavior. Add multiple tax rates per line only if the supported jurisdiction/business case requires them.

### P1-5. Financial reports, expenses and reminders

**Current:** [ReportingService](backend/src/main/java/com/logicore/olgax/intelligence/service/ReportingService.java) calls its payment-based totals an income statement, and labels tax from issued invoice totals as `taxCollected` regardless of whether the customer paid. Its aging report uses current invoice status and current `amountPaid` even for a past as-of date, so historical aging cannot be reconstructed reliably. [ExpenseService](backend/src/main/java/com/logicore/olgax/payment/service/ExpenseService.java) provides fixed categories, receipt/OCR review and CRUD but no branch or explicit approval/accounting-period workflow. [NotificationService.checkReminders](backend/src/main/java/com/logicore/olgax/intelligence/service/NotificationService.java) creates in-app alerts; it does not send reminder emails.

**Correct flow:**
- Label reports with their actual basis: cash receipts and expense-date totals are not necessarily an accrual income statement. Define revenue recognition, tax treatment, expense basis and refund/credit adjustments with an accountant. Label invoiced tax as such unless a cash-basis calculation is implemented.
- Build historical aging from issued documents and dated allocations/refunds/credits as of the selected date, not today's balance. Add authorized branch and consolidated filters, reporting timezone/currency and export metadata. Ensure branch totals reconcile with the organization total for the same scope and period.
- Capture branch, vendor, category, receipt, business date, currency and appropriate approval status for expenses; preserve audit history and decide how to correct entries in closed periods. Make category customization/approval optional for small users.
- Define per-organization/branch reminder rules, timezone, channel, customer contact preferences, delivery status and retry/deduplication. Recheck the outstanding balance before sending; never remind on paid, voided or draft invoices. Keep in-app alerts distinct from delivered email.

### P1-6. Everyday usability and data lifecycle

**Current:** The backend supports updating draft invoices, but the [invoice builder](frontend/src/features/billing/pages/InvoiceBuilderPage.tsx) creates via POST and the [invoice list](frontend/src/features/billing/pages/InvoicesPage.tsx) focuses on send/PDF. [InvoiceService.list](backend/src/main/java/com/logicore/olgax/billing/service/InvoiceService.java) returns only the first 200 results without a client-facing pagination contract. Organization settings update only a subset of organization fields ([OrganizationUpdateRequest](backend/src/main/java/com/logicore/olgax/auth/dto/OrganizationUpdateRequest.java)).

**Correct flow:** Provide draft edit, clear issue/send/void actions, preview with authoritative server calculations, search/filter/sort and real pagination. Make list metrics state whether they describe the page or all matching records. Onboarding should collect issuer, address, currency, tax and payment details as needed, with sensible optional fields and validation; support later updates without rewriting issued documents. Show explicit errors, delivery outcomes and empty states.

## Implementation sequence and migration

1. **Agree on policy:** legal entity/branch boundaries, customer visibility, roles, publication, numbering, currencies, tax, invoice corrections, settlement and refunds. Record jurisdiction-specific decisions separately; do not assume a universal tax rule.
2. **P0 containment:** restrict organization/audit reads, fix unauthenticated reset, block client draft access, guard invalid invoice/payment transitions and ensure simulated gateway behavior cannot be mistaken for a real charge. Add regression tests before enabling real data or payments.
3. **Identity and branch foundation:** introduce stable identity, memberships, branch and branch permissions; keep organization ownership on every record. Add an explicit active-context API and authorize server-side. Update the UI after the API enforces the model.
4. **Migrate existing data safely:** use versioned, reversible/tested migrations rather than relying solely on `spring.jpa.hibernate.ddl-auto=update` in [application.properties](backend/src/main/resources/application.properties). Back up and rehearse on a copy. Create one default branch per existing organization, backfill all affected historical records and memberships within the correct organization, preserve invoice numbers and issued history, then enforce constraints. Inventory and explicitly reconcile the currently generated same-email ADMIN/STAFF/CLIENT accounts and linked portal clients; do not automatically merge or delete accounts without a verified mapping and rollback plan. Validate counts, ownership and balances before and after; retain recovery procedures.
5. **Financial core:** implement lifecycle/immutable snapshots, transactional payment allocations, credit/correction policy and quote conversion. Only then add provider-specific checkout, verified webhooks, real refunds and reconciliation.
6. **Reporting and adoption:** make reports and reminders consume the corrected ledger/branch scope, then complete UI, portal, permission management and operational monitoring. Add import/export, backups and restoration checks for self-hosted use.

## Acceptance scenarios

Automate service and HTTP authorization tests plus a small number of frontend end-to-end flows. Use at least two organizations, two branches within one organization, two business users with different permissions, and two unrelated client contacts.

| Scenario | Expected result |
| --- | --- |
| Individual onboarding | One verified owner and one default branch; no artificial client/staff account; issue a first invoice without branch configuration. |
| Branch isolation | Branch A staff cannot list, access by ID, export, download PDFs/receipts, or modify Branch B transactions, even with guessed IDs or a forged branch parameter. An authorized head-office user can see both; another organization sees neither. |
| Client privacy | A client can access only their own published invoice/PDF and permitted payment history; drafts, other clients, organization user lists and audit logs are denied. Invite acceptance establishes the explicit relationship. |
| Role/session change | Removing access or changing a role prevents subsequent privileged requests with an existing token according to the agreed revocation policy; refresh and logout are tested. Password reset works while signed out. |
| Quote | Draft can be edited; rejected/expired/unaccepted quote cannot silently convert; a permitted accepted quote converts exactly once under concurrent requests, retaining agreed amounts and branch. |
| Partial payment and reminders | For a 100 invoice, record 40; balance is 60. Resend preserves payment progress and states 60 due. After the due date the invoice remains visibly partially paid and overdue; reminder uses 60. |
| Cancellation and refund | An invoice with recorded payment cannot be silently cancelled. A partial refund is linked to its original payment, cannot exceed the refundable amount, and changes balance only when the refund is confirmed under the chosen offline/provider policy. |
| Gateway | In demo mode no real payment is claimed. In provider test mode, duplicate and out-of-order webhooks or redirects cannot double-apply payment; wrong amount/currency/account and invalid signatures are rejected or routed to explicit reconciliation. |
| Historical document | Issue invoice, then change branch, organization, customer or currency settings: original issued PDF and tax amounts remain unchanged. Corrections produce an auditable linked record. |
| Reports | Verify paid/unpaid invoices, partial payments, refunds, credits and expenses in two periods. A historical aging report excludes later settlements; branch totals reconcile to the consolidated report for identical filters and reporting basis. |
| Migration | Rehearsed migration preserves each organization's records, account access, invoice numbers and opening balances; default-branch backfill does not leak data across organizations. Restore from backup is demonstrated. |

## Explicit decisions still needed

- Are branches merely locations, or can they be separate registered legal/tax entities?
- Are customers and price lists shared across all branches, and can a user belong to several organizations?
- Which invoice correction, tax, numbering and retention rules apply in each deployment jurisdiction?
- Which online payment provider(s), countries, currencies, merchant-account ownership and refund policies are required?
- Are online payments and email reminders mandatory for the university delivery, or acceptable as clearly marked demo features until provider integration is complete?
