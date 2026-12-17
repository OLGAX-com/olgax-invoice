# Business stories and complete invoice-management flows

## 1. Purpose

This document imagines a **configurable future system** for invoicing, payments, expenses, reporting, and client communication. It is not a description of features already implemented in this repository. For the code review, see [Invoice Flow Review](INVOICE_FLOW_REVIEW.md).

The same system should support:

- **One person:** a freelance web developer working alone, sending emails and collecting payments manually.
- **A growing agency:** a graphics, social-media, and multimedia business serving around **20 clients per day** with **50 staff**.
- **Multiple branches:** authorized staff work in one or more locations; management can see permitted consolidated information.

The numbers above are a story, **not a tested throughput or performance guarantee**. The system should be configurable: optional approvals, branches, portal, integrations, and automations must not make a freelancer follow enterprise processes.

### Reading the diagrams

| Label | Meaning |
| --- | --- |
| Manual today | A hypothetical business process outside the software. |
| System | A proposed capability; not necessarily present in the current repository. |
| External | The activity happens outside this system, such as a bank transfer, email app, or creative production. |
| Optional | Enabled only if useful and configured for that business. |

The four modules are retained, but their names are adjusted to reflect the real journey:

1. **People, Organization & Access**
2. **Clients, Quotations & Invoices**
3. **Payments, Expenses & Collections**
4. **Dashboard, Reports, Client Portal & Notifications**

---

## 2. Story A: freelance web developer

### 2.1 The people and work

Nimal is a freelance web developer. A cafe asks him to build a website. He communicates using his own email, prepares documents himself, and receives a bank transfer. He also buys a hosting subscription for the job. He does not have staff, a finance department, or branches.

### 2.2 Manual today

```mermaid
flowchart TD
    A[Cafe emails website request] --> B[Nimal discusses scope and price]
    B --> C[Creates quotation in a document]
    C --> D[Emails quotation manually]
    D --> E{Cafe agrees?}
    E -- No --> F[Revise or close discussion]
    E -- Yes --> G[Build website outside invoicing system]
    G --> H[Create invoice document]
    H --> I[Manually email invoice]
    I --> J[Cafe makes bank transfer]
    J --> K[Check bank account manually]
    K --> L[Update spreadsheet or notes]
    G --> M[Buy hosting and save receipt]
    M --> N[Manually add expense to spreadsheet]
    L --> O[Work out unpaid invoices and income]
    N --> O
```

**Where friction appears:** an old document may be reused, an invoice or receipt can be forgotten, payment status lives in a separate spreadsheet, and month-end totals require manual work.

### 2.3 Story with the proposed system

```mermaid
flowchart TD
    A[Owner registers and verifies email] --> B[Create business profile and default location]
    B --> C[Create cafe client record]
    C --> D[Build quote and preview PDF]
    D --> E[Download PDF and send from own email]
    E --> F[Record acceptance when cafe agrees]
    F --> G[Deliver website outside the system]
    G --> H[Convert accepted quote to invoice draft]
    H --> I[Review amount, dates and tax]
    I --> J[Issue and download invoice PDF]
    J --> K[Send from own email]
    K --> L[Record delivery separately]
    L --> M[Cafe transfers money externally]
    M --> N[Confirm bank receipt and record payment]
    G --> O[Record hosting expense and attach receipt]
    N --> P[See updated balance and reports]
    O --> P
```

Nimal is **not required** to configure automated email, online payments, a client portal, approvals, or extra branches. Downloading a PDF or copying a link does not prove delivery; he explicitly records the delivery outcome when needed.

### 2.4 One small example

1. Nimal agrees a website price of **LKR 100,000**, with no tax or discount for this *hypothetical example*.
2. He issues the invoice and emails the PDF himself. The invoice is open for **LKR 100,000**.
3. The cafe transfers **LKR 40,000**. After checking his bank, Nimal records it: **LKR 60,000 remains**.
4. The cafe later pays **LKR 60,000**. The invoice is fully paid.
5. Nimal records **LKR 12,000** for hosting with its receipt. A cash view for the same period shows **LKR 100,000 received**, **LKR 12,000 expense**, and **LKR 88,000 cash difference**, assuming no other activity. This is not automatically taxable profit.

---

## 3. Story B: graphics and multimedia agency

### 3.1 The people and work

Imagine **BrightFrame Studio**, a graphics, social-media, and multimedia agency. About 50 staff support approximately 20 clients per day. Some handle design and production; others manage client relationships, finance, and operations. The work may include social-media packages, graphic design, video production, and advertising-related expenses.

The agency starts with one office and later opens a second branch. A client may work with either branch. Some clients pay bank transfers; others may eventually pay through a payment provider. The agency's creative production tools and bank remain external to the invoice system.

### 3.2 Manual today

```mermaid
flowchart TD
    LEAD[Client contacts account manager] --> SCOPE[Manager and production team agree scope]
    SCOPE --> QUOTE[Manager creates quote in a document]
    QUOTE --> EMAIL[Manager emails client manually]
    EMAIL --> ACCEPT[Client accepts by email]
    ACCEPT --> WORK[Team produces and delivers creative work]
    WORK --> REQUEST[Manager asks finance to invoice]
    REQUEST --> DOC[Finance creates invoice document]
    DOC --> MAIL[Finance manually emails PDF]
    MAIL --> SHEET[Finance enters amount in shared spreadsheet]
    SHEET --> BANK[Client transfers money]
    BANK --> VERIFY[Finance checks bank statement]
    VERIFY --> UPDATE[Finance updates spreadsheet manually]
    WORK --> EXPENSE[Staff send receipt to finance]
    EXPENSE --> ESHEET[Finance enters expense in spreadsheet]
    UPDATE --> REPORT[Manager combines spreadsheet figures]
    ESHEET --> REPORT
    SHEET --> FOLLOW[Finance checks overdue rows and emails reminders]
```

### 3.3 Where a system helps

| Manual difficulty | Useful system response |
| --- | --- |
| Different staff edit or duplicate spreadsheets | One authorized record, activity history, and controlled edits. |
| Finance waits for details from account managers | Quote, client, branch, and invoice draft are linked. |
| A payment is received but the spreadsheet is not updated | Record payment against the invoice after confirmation; show remaining balance. |
| Receipts arrive in chat or email | Upload receipt, assign category and branch, and optionally request approval. |
| A manager cannot see branch results | Show only authorized branch or consolidated reports. |
| A client asks for another invoice copy | Provide a PDF manually or offer a securely configured portal. |

### 3.4 Agency story with the proposed system

```mermaid
flowchart TD
    A[Account manager registers client and brief] --> B[Create quote from services and agreed pricing]
    B --> C{Approval enabled?}
    C -- Yes --> D[Manager approves quote]
    C -- No --> E[Share quote]
    D --> E
    E --> F[Record client acceptance]
    F --> G[Creative team delivers work outside system]
    G --> H[Create invoice draft from quote or agreed milestone]
    H --> I[Finance reviews and issues invoice]
    I --> J[Finance emails PDF manually or uses configured delivery]
    J --> K[Client pays by bank or enabled gateway]
    K --> L[Finance confirms offline payment or provider confirms online payment]
    L --> M[Allocate payment and update balance]
    G --> N[Staff submit expense and receipt]
    N --> O[Approve if required and record payment status]
    M --> P[Branch and finance dashboards]
    O --> P
    P --> Q[Management reviews reports and exceptions]
```

The invoice system supports the commercial record; it does not have to replace the agency's design, project-management, payroll, or banking tools.

---

## 4. Whole-business operating picture

```mermaid
flowchart LR
    CLIENT[Client and contacts] --> SALES[Client and quotation]
    SALES --> WORK[Creative work outside system]
    WORK --> BILL[Invoice issue]
    BILL --> DELIVERY[Manual email, configured email or portal]
    DELIVERY --> COLLECTION[Manual or online payment]
    WORK --> SPEND[Expenses and receipts]
    COLLECTION --> FINANCE[Balances and financial records]
    SPEND --> FINANCE
    FINANCE --> REPORTS[Dashboard and reports]
    FINANCE --> NOTIFY[Notifications and reminders]
    ACCESS[Organization, branches and permissions] --> SALES
    ACCESS --> BILL
    ACCESS --> SPEND
    ACCESS --> REPORTS
    ACCESS --> NOTIFY
```

### People and typical responsibilities

| Actor | Typical work | Example access |
| --- | --- | --- |
| Freelancer / owner | All steps in one business | Full access to own organization. |
| Organization admin | Configure business, people, roles and branches | Organization-wide administration. |
| Branch manager | Oversee assigned branch and approvals | Assigned branches; not automatically all branches. |
| Account manager | Manage client, quote and invoice drafts | Assigned client/branch scope and granted actions. |
| Creative staff | Produce work; submit approved business expenses | Minimal client information and own expense submissions if granted. |
| Finance officer | Issue invoices, record payments and expenses | Permitted branches and financial actions. |
| Finance manager | Review reports, corrections and refunds | Explicit financial permissions and approved scope. |
| Client contact | View permitted issued documents and payment information | Only explicitly linked client accounts and published records. |

These are suggested roles, not hard-coded rules. The same person can perform several roles in a small business.

---

## 5. Module 1: People, Organization & Access

### 5.1 Organization setup and optional growth

```mermaid
flowchart TD
    START[Owner registers] --> VERIFY[Verify identity or email]
    VERIFY --> ORG[Create organization profile]
    ORG --> DEFAULT[Create default branch automatically]
    DEFAULT --> SETUP[Set currency, timezone, issuer and payment details]
    SETUP --> READY[Ready to create clients and invoices]
    READY --> GROW{Business grows?}
    GROW -- Staff --> INVITE[Invite people and assign permissions]
    GROW -- Branches --> BRANCH[Create extra branches]
    BRANCH --> ASSIGN[Assign staff to permitted branches]
    GROW -- No --> SOLO[Continue with simple owner workflow]
```

Organization means the configured business or legal entity. A branch is an operating location, **not automatically a separate company or taxpayer**. Separate legal entities require separate organizations unless a deliberately designed group model exists.

### 5.2 Staff invitation and access changes

```mermaid
flowchart TD
    ADMIN[Authorized admin] --> INV[Invite staff by email]
    INV --> TOKEN[Issue expiring single-use invitation]
    TOKEN --> ACCEPT[Staff accepts and sets credentials]
    ACCEPT --> MEMBERSHIP[Create organization membership]
    MEMBERSHIP --> ROLE[Assign role and action permissions]
    ROLE --> SCOPE[Assign permitted branch scope]
    SCOPE --> ACTIVE[Staff can sign in]
    ACTIVE --> CHANGE{Role or employment changes?}
    CHANGE -- Yes --> UPDATE[Update or disable membership]
    UPDATE --> REVOKE[Revoke or revalidate existing sessions]
    CHANGE -- No --> ACTIVE
```

### 5.3 Login, reset and request authorization

```mermaid
flowchart TD
    LOGIN[User signs in] --> CHECK{Credentials and account valid?}
    CHECK -- No --> DENY[Reject with safe error and audit]
    CHECK -- Yes --> SESSION[Issue short-lived access session]
    SESSION --> CHOOSE[Select permitted organization and branch if needed]
    CHOOSE --> REQ[Make API request]
    REQ --> AUTH[Validate session and current membership]
    AUTH --> RIGHTS{Action and record scope allowed?}
    RIGHTS -- Yes --> RESULT[Perform action and audit important changes]
    RIGHTS -- No --> FORBID[Deny access]
    SESSION --> LOGOUT[Logout or revoke session]
    RESET[Forgot password] --> RECOVER[Verify reset challenge and set new password]
    RECOVER --> INVALIDATE[Invalidate affected sessions]
```

JWT can carry a stable identity and session reference, but the backend must still apply current membership, role, branch and record checks. A branch selector or hidden UI button is not a security boundary.

### 5.4 Configuration choices

| Capability | Freelancer default | Growing agency option |
| --- | --- | --- |
| Branches | One hidden default branch | Several branches with explicit access. |
| Roles | Owner controls own records | Granular, configurable permissions. |
| Approvals | Off | Enable by action, amount, or policy. |
| Sessions | Sign in, sign out, password reset | Add session administration and stronger sign-in policies if needed. |
| Client sharing | Manual PDF | Manual PDF and/or configured portal. |

---

## 6. Module 2: Clients, Quotations & Invoices

### 6.1 Client and contact management

```mermaid
flowchart TD
    NEW[New inquiry or existing relationship] --> FIND{Existing client?}
    FIND -- Yes --> SELECT[Select authorized client record]
    FIND -- No --> CREATE[Create client with billing identity]
    CREATE --> CONTACT[Add billing and other contacts]
    CONTACT --> TERMS[Set optional terms and preferences]
    TERMS --> SELECT
    SELECT --> DECIDE{Next action}
    DECIDE -- Quote --> Q[Start quotation]
    DECIDE -- Direct invoice --> I[Start invoice draft]
    DECIDE -- Portal --> INV[Invite authorized contact]
    INV --> ACCEPT[Contact verifies and accepts]
    ACCEPT --> LINK[Link contact to permitted client records]
```

Client data may be shared across branches or restricted by assignment; choose and enforce one policy per deployment. Archive clients with financial history rather than deleting that history.

### 6.2 Quotation lifecycle

```mermaid
flowchart TD
    DRAFT[Draft quote] --> ITEMS[Add services, quantities and pricing]
    ITEMS --> CALC[Calculate discount and tax on server]
    CALC --> PREVIEW[Preview and review PDF]
    PREVIEW --> APPROVAL{Internal approval required?}
    APPROVAL -- Yes --> REVIEW[Authorized reviewer approves or requests changes]
    REVIEW --> PREVIEW
    REVIEW --> SEND
    APPROVAL -- No --> SEND[Issue or share quote]
    SEND --> DECISION{Client response}
    DECISION -- Accept --> ACCEPT[Record who accepted and when]
    DECISION -- Reject --> REJECT[Mark rejected]
    DECISION -- Changes --> REVISE[Revise or create new version]
    REVISE --> PREVIEW
    DECISION -- No response --> EXPIRE[Expire according to validity date]
    ACCEPT --> CONVERT[Create invoice draft or agreed milestone drafts]
```

Conversion policy depends on the contract: a simple quote may convert once, while an agency may invoice a deposit and later milestones. Track each conversion/allocation so the same work is not accidentally billed twice. Client acceptance can be recorded manually; a client portal is optional.

### 6.3 Invoice preparation and issue

```mermaid
flowchart TD
    SOURCE{Source} -->|Accepted quote| FROMQ[Copy approved quote details]
    SOURCE -->|Direct billing| DIRECT[Create invoice draft]
    FROMQ --> DRAFT[Review invoice draft]
    DIRECT --> DRAFT
    DRAFT --> DATA[Confirm client, branch, dates, currency and terms]
    DATA --> LINES[Add services, quantities, prices and discounts]
    LINES --> TAX[Calculate applicable tax and totals]
    TAX --> PREVIEW[Preview PDF and validate totals]
    PREVIEW --> APPROVAL{Approval required?}
    APPROVAL -- Yes --> REVIEW[Authorized finance review]
    REVIEW -- Changes requested --> DRAFT
    REVIEW -- Approved --> ISSUE
    APPROVAL -- No --> ISSUE[Issue invoice and preserve snapshot]
    ISSUE --> DELIVERY{Delivery method}
    DELIVERY -- Manual --> PDF[Download PDF and send through own email]
    DELIVERY -- Configured email --> QUEUE[Queue delivery and track outcome]
    DELIVERY -- Portal --> PUBLISH[Publish to authorized client contact]
    PDF --> MARK[Record delivery outcome if known]
    QUEUE --> MARK
    PUBLISH --> OPEN[Open invoice]
    MARK --> OPEN
```

**Issue** establishes the financial document; **delivery** is a separate event. An issued document remains historically stable when client or organization details later change.

### 6.4 Example calculation

The following rates and currency are illustrative, not tax advice:

| Step | Calculation | LKR |
| --- | --- | ---: |
| Services | Design 60,000 + video 40,000 | 100,000 |
| Discount | 10% of 100,000 | -10,000 |
| Taxable amount | 100,000 - 10,000 | 90,000 |
| Example tax | 15% of 90,000 | 13,500 |
| **Invoice total** | 90,000 + 13,500 | **103,500** |
| First payment | Confirmed bank payment | -40,000 |
| **Outstanding** | 103,500 - 40,000 | **63,500** |

Store the actual applicable tax rules, rounding, discount and currency with the issued document. Tax inclusivity, multiple rates, exemptions, early-payment discounts and credit notes are jurisdiction-specific configuration or design decisions.

### 6.5 Invoice lifecycle and correction

```mermaid
flowchart TD
    D[Draft] --> EDIT[Edit or discard before issue]
    EDIT --> D
    D --> ISSUE[Issue and lock issued snapshot]
    ISSUE --> OPEN[Open balance]
    OPEN --> PART[Partially paid]
    PART --> PAID[Paid in full]
    OPEN --> PAID
    OPEN --> LATE[Overdue if past due with balance]
    PART --> LATE
    LATE --> PAID
    ISSUE --> ERROR{Correction needed?}
    ERROR -- Yes --> DECIDE[Authorized void or credit workflow]
    DECIDE --> ALLOC{Payments exist?}
    ALLOC -- Yes --> RESOLVE[Resolve allocation, credit and refund policy]
    ALLOC -- No --> FINAL[Complete correction and retain audit]
    RESOLVE --> FINAL
    ERROR -- No --> OPEN
```

Overdue and partial payment may both apply at the same time. Resending an invoice must not reset its payment state. An issued invoice should be corrected rather than silently overwritten; the legal mechanism must be confirmed for each jurisdiction.

---

## 7. Module 3: Payments, Expenses & Collections

### 7.1 Manual payment collection

```mermaid
flowchart TD
    INV[Issued invoice with amount due] --> SEND[Client receives invoice]
    SEND --> TRANSFER[Client pays by bank, cash or other offline method]
    TRANSFER --> CHECK[Finance checks external evidence]
    CHECK --> RECORD[Record date, amount, method and reference]
    RECORD --> VERIFY{Valid amount and authorized invoice?}
    VERIFY -- No --> REVIEW[Investigate exception]
    VERIFY -- Yes --> APPLY[Allocate payment to invoice]
    APPLY --> LEFT{Balance remaining?}
    LEFT -- Yes --> PART[Show partial payment and balance]
    LEFT -- No --> PAID[Show paid and provide receipt]
```

If a client pays several invoices in one transfer, support an explicit allocation per invoice if the business needs it. Overpayments, deposits and unallocated money require a defined credit policy; do not silently discard or double-apply funds.

### 7.2 Optional provider payment

```mermaid
sequenceDiagram
    participant C as Client
    participant S as Invoice system
    participant P as Payment provider
    participant F as Finance
    C->>S: Open authorized issued invoice
    C->>S: Choose configured online payment
    S->>P: Create checkout for amount and currency
    P-->>C: Display provider-hosted checkout
    C->>P: Submit payment
    P-->>C: Show payment result
    P->>S: Send signed payment event
    S->>S: Verify signature, account, amount, currency and event ID
    S->>S: Apply confirmed payment once
    S-->>C: Show confirmed status or pending status
    S-->>F: Make payment and reconciliation details available
```

A browser redirect is not proof of payment. Provider availability, account eligibility, fees, currency support, webhook requirements and settlement are deployment-specific. A real Stripe or PayPal integration must use each provider's actual API and verification rules.

### 7.3 Refund and credit correction

```mermaid
flowchart TD
    ASK[Client requests refund or billing correction] --> REVIEW[Authorized finance reviews reason]
    REVIEW --> POLICY{What is agreed?}
    POLICY -- Refund only --> AMOUNT[Check refundable amount]
    POLICY -- Reduce charge --> CREDIT[Create authorized credit or correction]
    CREDIT --> AMOUNT
    AMOUNT --> METHOD{Original payment method}
    METHOD -- Offline --> OFFLINE[Refund outside system and record confirmation]
    METHOD -- Provider --> REQUEST[Request refund from provider]
    REQUEST --> RESULT{Provider outcome}
    RESULT -- Pending --> WAIT[Keep refund pending]
    RESULT -- Failed --> FIX[Show failure and reconcile]
    RESULT -- Confirmed --> RECORD[Record confirmed linked refund]
    OFFLINE --> RECORD
    RECORD --> BAL[Recalculate invoice, client credit and reports]
```

A refund does not automatically mean the invoice value should decrease. If a valid credit is also issued, both the credit and refund affect the resulting balance according to the agreed accounting policy.

### 7.4 Expense from purchase to report

```mermaid
flowchart TD
    NEED[Staff buys software, equipment or production service] --> RECEIPT[Keep receipt]
    RECEIPT --> ENTRY[Enter vendor, amount, date, category and branch]
    ENTRY --> UPLOAD[Attach receipt]
    UPLOAD --> OCR{Optional OCR enabled?}
    OCR -- Yes --> SUGGEST[Suggest fields for human review]
    OCR -- No --> REVIEW[Review entered details]
    SUGGEST --> REVIEW
    REVIEW --> APPROVAL{Approval required?}
    APPROVAL -- Yes --> MANAGER[Manager approves or rejects]
    MANAGER -- Rejected --> REVIEW
    MANAGER -- Approved --> SAVE[Save approved expense]
    APPROVAL -- No --> SAVE
    SAVE --> SETTLED{Already paid?}
    SETTLED -- Yes --> PAID[Record payment evidence]
    SETTLED -- No --> UNPAID[Mark unpaid until settled]
    PAID --> REPORT[Include in reports according to stated basis]
    UNPAID --> REPORT
```

Differentiate supplier expense, payment, and employee reimbursement. If reimbursement is enabled, track submission, approval, reimbursement payment and audit separately. These features may be omitted or simplified for a solo user.

### 7.5 Reminder and collection

```mermaid
flowchart TD
    RULE[Configure due dates, channels and reminder schedule] --> CLOCK[Scheduled evaluation in business timezone]
    CLOCK --> DUE{Issued invoice has outstanding balance?}
    DUE -- No --> STOP[Do not remind]
    DUE -- Yes --> PREF[Check client contact preferences and permissions]
    PREF --> DEDUP[Check reminder has not already been sent]
    DEDUP --> CHOICE{Delivery mode}
    CHOICE -- Manual --> TASK[Create finance follow-up task]
    TASK --> PERSONAL[Staff sends email or calls externally]
    PERSONAL --> LOG[Record follow-up outcome]
    CHOICE -- Automatic --> SEND[Queue configured reminder]
    SEND --> DELIVERY[Track delivery and safe retry]
    DELIVERY --> LOG
```

Recheck the outstanding balance immediately before delivery. Automated messaging is optional; do not assume SMTP or another provider is configured.

---

## 8. Module 4: Dashboard, Reports, Client Portal & Notifications

### 8.1 What each person needs to see

```mermaid
flowchart TD
    RECORDS[Invoices, credits, payments and expenses] --> SCOPE[Apply organization and branch permissions]
    SCOPE --> OWNER[Owner: outstanding, receipts and expenses]
    SCOPE --> BRANCH[Branch manager: permitted branch activity]
    SCOPE --> FINANCE[Finance: balances, aging and exceptions]
    SCOPE --> HQ[Authorized management: consolidated view]
    SCOPE --> CLIENT[Client: own published documents and payments]
```

Sensitive dashboards are permission-controlled: a designer does not automatically need company-wide payroll, profit, or client payment information.

### 8.2 Reporting flows

```mermaid
flowchart TD
    INPUT[Select organization, permitted branch and dates] --> BASIS{Report type}
    BASIS -- Cash --> CASH[Receipts and payments by transaction date]
    BASIS -- Outstanding --> AGE[Aging as of selected date]
    BASIS -- Tax --> TAX[Tax summary using agreed reporting basis]
    BASIS -- Income --> INCOME[Income report using defined accounting rules]
    CASH --> SHOW[Show currency, period, scope and basis]
    AGE --> SHOW
    TAX --> SHOW
    INCOME --> SHOW
    SHOW --> EXPORT[Export if authorized]
```

- A historical aging report reconstructs balances **as of** the chosen date from dated transactions.
- Cash received is not automatically recognized revenue, and invoiced tax is not necessarily tax collected.
- Consolidated totals must not add different currencies without an explicit conversion policy.
- In the agency story, finance can compare branch activity only where branch permissions allow it.

### 8.3 Client portal

```mermaid
flowchart TD
    INVITE[Business invites client contact] --> ACCEPT[Contact verifies and accepts]
    ACCEPT --> LOGIN[Contact signs in]
    LOGIN --> AUTH[Resolve authorized organization and client links]
    AUTH --> LIST[Show published invoices and permitted history]
    LIST --> PDF[View or download PDF]
    LIST --> DETAILS[View amount paid and outstanding]
    LIST --> ONLINE{Online payment enabled?}
    ONLINE -- Yes --> PAY[Start provider checkout]
    ONLINE -- No --> OFFLINE[Show agreed offline payment instructions]
    PAY --> STATUS[Show pending or confirmed payment]
    OFFLINE --> STATUS
```

Do not expose another customer's invoices, internal drafts, organization user lists, or internal audit logs. If a contact is linked to multiple clients or organizations, require explicit authorized selection.

### 8.4 Notification center

```mermaid
flowchart LR
    EVENT[Invoice issued, payment confirmed or action required] --> POLICY[Check recipient, permission and preferences]
    POLICY --> INAPP[Create in-app notification]
    POLICY --> OPTIONAL{External delivery enabled?}
    OPTIONAL -- Yes --> QUEUE[Queue email or other configured channel]
    OPTIONAL -- No --> ONLY[Keep in-app or manual workflow]
    QUEUE --> RESULT[Track delivery, failure and retry]
    INAPP --> READ[Recipient marks notification read]
```

Only send appropriate information to each recipient. A payment anomaly for finance is not automatically a client-facing notification.

---

## 9. Multi-branch agency example

BrightFrame opens a second location. The client relationship is shared at the organization level **for this example**, but transactions have an owning branch. Whether branches share clients and catalog prices is a business configuration decision.

```mermaid
flowchart TD
    ORG[BrightFrame organization] --> SHARED[Shared client and catalog records]
    ORG --> B1[Branch A]
    ORG --> B2[Branch B]
    STAFFA[Branch A account manager] --> B1
    STAFFB[Branch B account manager] --> B2
    FIN[Authorized finance team] --> B1
    FIN --> B2
    B1 --> QA[Branch A quote and invoice]
    B2 --> QB[Branch B quote and invoice]
    SHARED --> QA
    SHARED --> QB
    QA --> RA[Branch A results]
    QB --> RB[Branch B results]
    RA --> HQ[Authorized consolidated management report]
    RB --> HQ
```

1. Branch A prepares a quote for a client and issues an invoice under Branch A.
2. A Branch A-only user cannot retrieve Branch B's invoice by guessing its ID.
3. An authorized finance user records a payment against Branch A's invoice; the transaction stays associated with the appropriate branch.
4. Branch B records its own multimedia expense and receipt.
5. Management selects Branch A, Branch B, or a permitted consolidated report. Consolidation follows the same dates, currency and accounting basis.
6. If Branch B closes, its historical documents remain available to authorized users; closure does not erase the records.

---

## 10. Daily and month-end stories

### 10.1 Agency working day

```mermaid
flowchart TD
    MORNING[Morning: managers review assigned clients] --> QUOTES[Prepare or follow up quotations]
    QUOTES --> WORK[Creative staff deliver work externally]
    WORK --> INVOICE[Finance reviews ready-to-bill work]
    INVOICE --> SEND[Issue and deliver invoices]
    SEND --> BANK[Check bank or provider confirmations]
    BANK --> RECORD[Record or reconcile payments]
    WORK --> EXPENSE[Submit receipts and expenses]
    EXPENSE --> REVIEW[Review exceptions and optional approvals]
    RECORD --> REVIEW
    REVIEW --> CLOSE[End of day: outstanding balances and follow-ups]
```

### 10.2 Month-end

```mermaid
flowchart TD
    A[Select period and authorized branch scope] --> B[Reconcile bank and provider payments]
    B --> C[Review unpaid invoices and overdue balances]
    C --> D[Review expenses, receipts and reimbursement status]
    D --> E[Review credits, refunds and unresolved exceptions]
    E --> F[Generate cash, aging and tax reports]
    F --> G[Accountant reviews basis and adjustments]
    G --> H[Export or retain approved reports]
    H --> I[Close period if configured and authorized]
```

Period closing, approval, accounting export, and bank reconciliation are advanced optional capabilities. The freelancer can use the basic invoice, payment, expense and report flows without enabling them.

---

## 11. Optionality and boundaries

```mermaid
flowchart LR
    CORE[Core: client, invoice, manual payment, expense and PDF]
    CORE --> OPTIONAL[Optional capabilities]
    OPTIONAL --> QUOTE[Quotations]
    OPTIONAL --> BRANCH[Multiple branches]
    OPTIONAL --> APPROVAL[Approvals]
    OPTIONAL --> PORTAL[Client portal]
    OPTIONAL --> EMAIL[Automated email]
    OPTIONAL --> GATEWAY[Online gateway]
    OPTIONAL --> ADVANCED[Advanced finance and integrations]
```

| Area | Important boundary |
| --- | --- |
| Work delivery | Creative production and project management can remain external; link references if useful. |
| Email | The user may send PDFs through their own email. Automated sending requires a configured mail service and delivery tracking. |
| Payments | Offline payment needs human confirmation. Online payment requires a real provider account and verified events. |
| Accounting | Reports require a defined accounting basis; the system is not automatically a complete general ledger or tax filing service. |
| Legal and tax | Numbering, invoice corrections, tax rates, retention and legal entity structure depend on jurisdiction and business policy. |
| Self-hosting | The business remains responsible for deployment, access, backup, restore, monitoring and configured external services. |

---

## 12. Scenario acceptance checklist

| Scenario | Expected outcome |
| --- | --- |
| Freelancer starts alone | Registers once, creates a business and immediately uses a default location without branch administration. |
| Freelancer uses manual email | Downloads an issued invoice PDF and sends it externally; the system does not claim delivery without evidence or a user-recorded outcome. |
| Partial bank payment | A 100,000 invoice with 40,000 confirmed payment displays 60,000 outstanding; resending does not reset payment progress. |
| Agency work across teams | Account manager prepares a quote, authorized finance issues the invoice, and creative staff only see or change what their permissions allow. |
| Receipt and expense | Staff attach a receipt; approval is enforced only if enabled; unpaid expenses are distinguishable from paid ones. |
| Client portal | A linked client sees only their own published records and cannot access drafts or another client. |
| Real online payment | A validated provider success event applies payment once, including on duplicate webhook delivery; a redirect alone does not mark it paid. |
| Refund | A failed or pending provider refund is not recorded as completed; any credit and refund are separately auditable. |
| Multi-branch | Branch-only staff cannot access another branch's documents by changing a URL or request parameter. |
| Historical report | Reports for an earlier date are not changed by a payment made after that date; scope and accounting basis are visible. |
| Growth | Optional features can be enabled as the business grows without recreating the organization or losing prior history. |

These are proposed acceptance conditions, not claims that the current application passes them.
