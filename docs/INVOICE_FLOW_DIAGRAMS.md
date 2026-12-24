# Invoice management: workflow diagrams

The diagrams marked **Current** summarize the reviewed code. **Proposed** diagrams show recommended behavior, not implemented features. See [the detailed review](INVOICE_FLOW_REVIEW.md) for evidence, priorities, and open business decisions.

## 1. Organization and branch structure

### Current

```mermaid
flowchart LR
    U[User] --> O[Organization]
    O --> C[Clients]
    O --> I[Invoices and quotations]
    O --> P[Payments and expenses]
    O --> R[Organization-wide reports]
    N[No branch model or branch access scope]
```

### Proposed

```mermaid
flowchart TD
    U[Person] --> M[Organization membership and permissions]
    M --> O[Organization / legal entity]
    O --> B1[Default branch]
    O --> B2[Other branches - optional]
    M --> A[Authorized branch assignments]
    A --> B1
    A --> B2
    O --> C[Organization client and catalog records]
    B1 --> T1[Branch transactions]
    B2 --> T2[Branch transactions]
    T1 --> R[Permitted branch or consolidated reports]
    T2 --> R
```

| Business | Setup |
| --- | --- |
| Individual | One owner, one default branch; branch setup hidden. |
| Single location | Default branch; optional staff. |
| Multi-branch | Multiple branches; branch assignments and authorized consolidated view. |
| Separate legal entities | Separate organizations unless business rules establish otherwise. |

## 2. Registration, invitation and access

### Current

```mermaid
flowchart LR
    R[Register email] --> O[Create organization]
    O --> A[Create admin account]
    O --> S[Create staff account]
    O --> C[Create client account and client record]
    A --> V[Verify registration email]
    S --> V
    C --> V
```

### Proposed

```mermaid
flowchart TD
    R[Owner registers] --> V[Verify email]
    V --> O[Create organization and default branch]
    O --> W[Owner starts invoicing]
    W --> Q{Invite someone?}
    Q -- Staff --> I[Send expiring invitation]
    I --> E[Staff accepts and sets credentials]
    E --> G[Assign role and permitted branches]
    Q -- Client --> C[Create client and invite contact]
    C --> X[Client verifies and sets credentials]
    X --> L[Link contact to authorized client records]
    Q -- No --> W
```

```mermaid
flowchart LR
    REQ[API request] --> ID[Validate session and current identity]
    ID --> ORG[Check active organization membership]
    ORG --> PERM[Check action permission]
    PERM --> BR[Check branch or client scope]
    BR --> DATA[Return only authorized records]
    PERM -. denied .-> NO[Reject request]
    BR -. denied .-> NO
```

Session changes, logout, password reset and access removal must invalidate or recheck permissions according to the agreed session policy.

## 3. Client-to-invoice journey

### Current: quotation gap

```mermaid
flowchart LR
    C[Create client] --> Q[Create draft quotation]
    Q --> CONV[Convert to invoice draft]
    CONV --> I[Invoice]
    GAP[No quote edit, send or acceptance workflow]
```

### Proposed: quotation optional

```mermaid
flowchart TD
    C[Create or select client] --> CHOICE{Quotation needed?}
    CHOICE -- No --> INV[Create invoice draft]
    CHOICE -- Yes --> Q[Draft quotation]
    Q --> SEND[Send or share quotation]
    SEND --> DEC{Client decision}
    DEC -- Accepted --> ACCEPT[Record acceptance]
    DEC -- Rejected --> END[Close quotation]
    DEC -- Expired --> RENEW[Renew or close]
    ACCEPT --> CONV[Convert once to invoice draft]
    CONV --> INV
    INV --> PREVIEW[Review items, tax, currency and branch]
    PREVIEW --> ISSUE[Issue invoice]
    ISSUE --> DELIVERY[Send or share invoice]
    DELIVERY --> PAY[Collect payment]
```

Acceptance, renewal and overrides require agreed business policy and authorization.

## 4. Invoice state and corrections

### Current: state issues

```mermaid
flowchart TD
    D[Draft] --> S[Sent]
    S --> P[Partially paid]
    P --> RS[Resend]
    RS --> RESET[Status set to sent or overdue]
    P --> CANCEL[Cancellation currently allowed]
    CANCEL --> BLOCK[Refund blocked on cancelled invoice]
    S --> O[Overdue scan]
    P -. not selected by overdue scan .-> O
```

### Proposed: document state and payment progress

```mermaid
flowchart TD
    D[Draft] -->|Issue and snapshot| OPEN[Issued / open]
    D -->|Discard| DISCARD[Discarded draft]
    OPEN -->|Full net payment| PAID[Paid]
    OPEN -->|Authorized correction| CORR[Void or linked credit / correction]
    PAID -->|Confirmed refund or adjustment| RECHECK{Outstanding balance?}
    RECHECK -- Positive --> OPEN
    RECHECK -- Zero --> PAID
    OPEN --> PROGRESS[Payment progress: unpaid or partially paid]
    OPEN --> TIME[Due date: current or overdue]
    CORR --> CHECK{Payments allocated?}
    CHECK -- Yes --> RESOLVE[Resolve refund, unallocation or credit first]
    CHECK -- No --> FINAL[Complete authorized correction]
```

Payment progress and overdue status are separate; resending does not change either. Correction and refund rules require local accounting and legal review.

## 5. Payment, gateway and refund

### Current

```mermaid
flowchart LR
    I[Invoice] --> M[Record manual payment]
    I --> T[Create simulated gateway checkout]
    T --> U[Local test URL]
    M --> B[Update invoice balance]
    R[Record local refund] --> B
```

The current checkout is simulated; the local refund record does not itself send money through a provider.

### Proposed

```mermaid
flowchart TD
    I[Issued invoice with balance] --> METHOD{Payment method}
    METHOD -- Offline --> RECORD[Authorized user records payment and reference]
    RECORD --> APPLY[Apply payment once]
    METHOD -- Online --> SESSION[Create provider-hosted checkout]
    SESSION --> CUSTOMER[Customer pays provider]
    CUSTOMER --> EVENT[Provider sends webhook]
    EVENT --> VERIFY[Verify signature, merchant, amount and currency]
    VERIFY --> UNIQUE{New valid event?}
    UNIQUE -- Yes --> APPLY
    UNIQUE -- Duplicate --> IGNORE[Return successful acknowledgement]
    UNIQUE -- Invalid or mismatch --> REVIEW[Reject or reconcile explicitly]
    APPLY --> BAL[Recalculate invoice balance]
    BAL --> RECEIPT[Show payment status and receipt]
```

```mermaid
flowchart TD
    REQUEST[Authorized refund request] --> CHECK[Check refundable balance and policy]
    CHECK --> KIND{Original payment}
    KIND -- Provider --> PROVIDER[Request provider refund]
    PROVIDER --> CONFIRM[Verify provider refund outcome]
    KIND -- Offline --> OFFLINE[Record confirmed offline refund]
    CONFIRM --> LEDGER[Record linked refund and recalculate]
    OFFLINE --> LEDGER
    LEDGER --> CORRECTION[Apply invoice credit or correction if required]
```

## 6. Client portal and reminders

### Current vs proposed portal visibility

```mermaid
flowchart LR
    CUR[Current: linked client] --> ALL[All client invoices returned]
    ALL --> DRAFT[Draft invoice can appear and PDF can be fetched]
    PROP[Proposed: verified client contact] --> SCOPE[Check organization and client link]
    SCOPE --> PUB[Only permitted published documents]
    PUB --> PDF[View or download invoice]
    PUB --> PAY[Pay outstanding balance when gateway is enabled]
```

### Proposed reminders

```mermaid
flowchart LR
    JOB[Scheduled rule in business timezone] --> OPEN[Select issued unpaid balances]
    OPEN --> CHECK[Recheck balance and customer preferences]
    CHECK --> DEDUP[Deduplicate reminder]
    DEDUP --> CHANNEL{Configured channel}
    CHANNEL -- In-app --> ALERT[Create notification]
    CHANNEL -- Email --> EMAIL[Queue delivery]
    EMAIL --> STATUS[Record sent or failed and retry safely]
```

Current scheduling creates in-app alerts; it does not send reminder emails.

## 7. Expenses and reports

```mermaid
flowchart TD
    E[Capture expense and branch] --> R[Attach receipt and review OCR]
    R --> A{Approval required?}
    A -- Yes --> APPROVE[Authorized approval]
    A -- No --> SAVE[Save expense]
    APPROVE --> SAVE
    SAVE --> REPORT[Branch or consolidated reporting]
    I[Issued invoices and credits] --> REPORT
    P[Dated payments and refunds] --> REPORT
    REPORT --> CASH[Cash receipts and expenses]
    REPORT --> TAX[Tax summary with stated basis]
    REPORT --> AGING[Aging as of selected date]
```

Historical aging must use balances as of the selected date, not today's balance. Tax and income reporting depend on agreed accounting rules.

## 8. Implementation order and existing-data migration

```mermaid
flowchart LR
    P0[1. Access, portal and financial safety] --> POLICY[2. Agree legal and business rules]
    POLICY --> MODEL[3. Identity, memberships and branches]
    MODEL --> MIGRATE[4. Back up, migrate and verify existing data]
    MIGRATE --> CORE[5. Invoice, quote and payment lifecycle]
    CORE --> GATEWAY[6. Real gateway and reconciliation]
    CORE --> REPORTS[7. Branch reports and reminders]
    GATEWAY --> TEST[8. End-to-end and isolation tests]
    REPORTS --> TEST
```

```mermaid
flowchart TD
    BACKUP[Back up database and rehearse restore] --> DEFAULT[Create default branch per organization]
    DEFAULT --> MAP[Backfill records to their own organization branch]
    MAP --> USERS[Review and map existing role accounts and portal links]
    USERS --> VERIFY[Compare ownership, counts, invoice numbers and balances]
    VERIFY --> OK{Verification passes?}
    OK -- Yes --> CONSTRAINTS[Enforce new constraints and release]
    OK -- No --> RECOVER[Stop and use documented recovery plan]
```
