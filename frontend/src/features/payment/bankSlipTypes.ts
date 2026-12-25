export type BankSlipStatus =
    | 'PENDING'
    | 'APPROVED'
    | 'REJECTED'

export interface BankSlip {
    id: number
    organizationId: number
    branchId: number
    invoiceId: number
    clientId: number
    originalFilename: string
    amount: number | null
    paymentReference: string | null
    paymentDate: string | null
    ocrRawText: string | null
    ocrConfidence: number | null
    requiresManualCheck: boolean
    status: BankSlipStatus
    paymentId: number | null
    reviewNote: string | null
    uploadedAt: string
    reviewedAt: string | null
}

export interface BankSlipReviewRequest {
    approved: boolean
    amount?: number
    paymentReference?: string
    paymentDate?: string
    reviewNote: string
}