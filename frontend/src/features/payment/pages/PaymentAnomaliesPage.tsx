/**
 * Payment Anomalies Page component/module.
 * This module has no dedicated props contract.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useCallback, useEffect, useState } from 'react'
import { Badge, Button, Callout, DataTable, EmptyState, Feedback, SectionHeading } from '../../../components/ui'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../../billing/utils'
import { useAuth } from '../../../context/useAuth'
import type { Payment } from '../types'

export function PaymentAnomaliesPage() {
  const { user } = useAuth()
  const canResolve = user?.role === 'ADMIN' || user?.role === 'MANAGER'
  const currency = user?.currency ?? 'USD'
  const [payments, setPayments] = useState<Payment[]>([])
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [processingId, setProcessingId] = useState<number | null>(null)

  const loadAnomalies = useCallback(async () => {
    const { data } = await api.get<Payment[]>('/payments/anomalies')
    setPayments(data)
  }, [])

  useEffect(() => {
    api.get<Payment[]>('/payments/anomalies')
      .then(({ data }) => setPayments(data))
      .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
  }, [])

  const resolve = async (payment: Payment, decision: 'APPROVE' | 'REJECT') => {
    setError('')
    setMessage('')
    setProcessingId(payment.id)
    try {
      await api.post(`/payments/anomalies/${payment.id}/resolve`, {
        decision,
        notes: decision === 'APPROVE' ? 'Approved after manual review' : 'Rejected after manual review',
      })
      await loadAnomalies()
      setMessage(decision === 'APPROVE'
        ? `Payment ${payment.id} was approved and matched to its invoice.`
        : `Payment ${payment.id} was rejected.`)
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setProcessingId(null)
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeading
        title="Payment anomaly review"
        subtitle="Resolve payments held by transaction risk checks."
      />
      <Callout variant="warning" title="Review before matching">
        Approval applies the payment to its invoice. Payments exceeding the open balance, reusing a gateway reference, or linked to closed invoices cannot be approved.
      </Callout>
      {error && <Feedback type="error" message={error} />}
      {message && <Feedback type="success" message={message} />}
      {payments.length === 0 ? (
        <EmptyState title="No payment anomalies" description="Flagged payments requiring a decision will appear here." />
      ) : (
        <DataTable headers={['Date', 'Invoice', 'Method', 'Amount', 'Anomaly reason', canResolve ? 'Actions' : 'Review access']}>
          {payments.map((payment) => (
            <tr key={payment.id}>
              <td className="px-4 py-3">{new Date(payment.paymentDate).toLocaleString()}</td>
              <td className="px-4 py-3">{payment.invoiceNumber ?? '—'}</td>
              <td className="px-4 py-3">{payment.paymentMethod.replace('_', ' ')}</td>
              <td className="px-4 py-3">{money(payment.amount, currency)}</td>
              <td className="px-4 py-3">
                <Badge status="error" label={payment.anomalyReason ?? 'Payment requires review'} />
              </td>
              <td className="px-4 py-3">
                {canResolve
                  ? <div className="flex flex-wrap gap-2">
                    <Button
                      isLoading={processingId === payment.id}
                      onClick={() => void resolve(payment, 'APPROVE')}
                    >
                      Approve &amp; Match
                    </Button>
                    <Button
                      variant="destructive"
                      disabled={processingId === payment.id}
                      onClick={() => void resolve(payment, 'REJECT')}
                    >
                      Reject
                    </Button>
                  </div>
                  : <span className="text-xs text-muted">Admin or manager approval required</span>}
              </td>
            </tr>
          ))}
        </DataTable>
      )}
    </div>
  )
}
