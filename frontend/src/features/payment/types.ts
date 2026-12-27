export type PaymentStatus = 'COMPLETED' | 'PARTIAL' | 'PENDING' | 'FAILED' | 'REFUNDED'
export type PaymentMethod = 'CASH' | 'BANK_TRANSFER' | 'STRIPE' | 'PAYPAL' | 'PAYHERE'
export interface Payment {
  id: number
  invoiceId: number | null
  invoiceNumber: string | null
  originalPaymentId: number | null
  amount: number
  paymentDate: string
  paymentMethod: PaymentMethod
  gatewayReference: string | null
  status: PaymentStatus
  isAnomaly: boolean
  anomalyReason: string | null
  refundReason: string | null
  notes: string | null
}

export interface InvoiceOption {
  id: number
  invoiceNumber: string
  clientName: string
  amountDue: number
  status: string
}

export interface Expense {
  id: number
  vendor: string
  amount: number
  expenseDate: string
  paidOn: string | null
  currency: string | null
  category: string
  receiptImageUrl: string | null
  ocrRawText: string | null
  ocrConfidenceScore: number | null
  requiresManualCheck: boolean
  notes: string | null
  createdAt: string
  branchId: number | null
  approvalStatus: 'NOT_REQUIRED' | 'PENDING_APPROVAL' | 'APPROVED' | 'REJECTED'
  paymentStatus: 'PAID' | 'UNPAID'
}

export interface OcrExtraction {
  vendor: string | null
  amount: number | null
  expenseDate: string | null
  suggestedCategory: string
  confidenceScore: number
  requiresManualCheck: boolean
  receiptImageUrl: string
  rawText: string
}

export interface ExpensePayload {
  vendor: string
  amount: number
  expenseDate: string
  paid?: boolean
  paidOn?: string | null
  category: string
  receiptImageUrl: string | null
  ocrRawText: string | null
  ocrConfidenceScore: number | null
  requiresManualCheck: boolean
  reviewed: boolean
  notes: string | null
  branchId?: number | null
  approvalStatus?: 'NOT_REQUIRED' | 'PENDING_APPROVAL' | 'APPROVED' | 'REJECTED'
}
