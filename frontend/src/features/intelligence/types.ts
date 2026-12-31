
export interface MonthlyTrend {
  month: string
  revenue: number
  expense: number
}

export interface RecentInvoice {
  id: number
  invoiceNumber: string
  clientName: string
  issueDate: string
  dueDate: string
  status: string
  amountDue: number
}

export interface DashboardSummary {
  totalRevenue: number
  outstandingBalance: number
  overdueInvoiceCount: number
  overdueAmount: number
  monthlyExpenses: number
  netProfit: number
  projected90DayGrowth: number
  monthlyTrends: MonthlyTrend[]
  recentInvoices: RecentInvoice[]
  aiInsights: string[]
}

export interface CashFlowProjection {
  targetDate: string
  projectedInflow: number
  projectedOutflow: number
  confidenceLower: number
  confidenceUpper: number
}

export interface CashFlowForecast {
  forecastRunDate: string
  projections: CashFlowProjection[]
  anomalies: string[]
  projectedNetCashFlow: number
}

export interface FinancialReport {
  reportType: 'INCOME_STATEMENT' | 'TAX_SUMMARY' | 'AGING_REPORT'
  generatedAt: string
  rows: Array<Record<string, string | number | null>>
  totals: Record<string, number>
}

export interface NotificationAlert {
  id: number
  type:
    | 'PAYMENT_REMINDER'
    | 'PAYMENT_CONFIRMED'
    | 'SECURITY_ALERT'
    | 'ANOMALY_ALERT'
    | 'INVOICE_SENT'
    | 'QUOTATION_SENT'
    | 'QUOTATION_DECISION'
  title: string
  message: string
  isRead: boolean
  createdAt: string
  invoiceId?: number | null
  paymentId?: number | null
}

export interface NotificationCenter {
  unreadCount: number
  alerts: NotificationAlert[]
}

export interface ReminderRule {
  daysBeforeDue: number
  firstOverdueAfterDays: number
  repeatEveryDays: number
  minimumBalance: number
  enabled: boolean
}

export interface PortalInvoice {
  id: number
  invoiceNumber: string
  issueDate: string
  dueDate: string
  status:
    | 'DRAFT'
    | 'SENT'
    | 'ISSUED'
    | 'PARTIALLY_PAID'
    | 'PAID'
    | 'OVERDUE'
    | 'CANCELLED'
  grandTotal: number
  amountPaid: number
  amountDue: number
  currency: string | null
}

export interface PortalPayment {
  id: number
  invoiceId: number
  invoiceNumber: string
  amount: number
  paymentDate: string
  paymentMethod: string
  status: string
  currency: string | null
}

export interface PortalQuotation {
  id: number
  quotationNumber: string
  issueDate: string
  validUntil: string | null
  status: 'SENT' | 'ACCEPTED' | 'REJECTED'
  grandTotal: number
  currency: string | null
  acceptedAt: string | null
  acceptanceEvidence: string | null
}

export interface PortalNotification {
  id: number
  type: string
  title: string
  message: string
  isRead: boolean
  createdAt: string
}

export interface PortalDashboard {
  clientName: string
  totalInvoiced: number
  totalPaid: number
  outstandingBalance: number
  invoices: PortalInvoice[]
  payments: PortalPayment[]
  demoCheckoutEnabled: boolean
  balances: Array<{
    currency: string | null
    invoiced: number
    paid: number
    outstanding: number
  }>
  quotations: PortalQuotation[]
  notifications: PortalNotification[]
}

export interface AssistantInvoiceReference {
  id: number
  invoiceNumber: string
  status: string
  dueDate: string
  amountDue: number
}

export interface AssistantAnswer {
  answer: string
  outOfScope: boolean
  referencedInvoices: AssistantInvoiceReference[]
}
