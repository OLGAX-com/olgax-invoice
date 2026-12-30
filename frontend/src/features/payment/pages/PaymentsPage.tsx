/**
 * Payments Page component/module.
 * This module has no dedicated props contract.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { Badge, Button, DataTable, Dialog, EmptyState, Feedback, Input, MetricCard, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../../billing/utils'
import type { InvoiceOption, Payment, PaymentMethod, PaymentStatus } from '../types'

const paymentMethods: PaymentMethod[] = ['CASH', 'BANK_TRANSFER']

function isPaymentMethod(value: string): value is PaymentMethod {
  return paymentMethods.some((method) => method === value)
}

function statusStyle(status: PaymentStatus): 'success' | 'warning' | 'error' | 'neutral' {
  if (status === 'COMPLETED') return 'success'
  if (status === 'PARTIAL' || status === 'PENDING') return 'warning'
  if (status === 'FAILED') return 'error'
  return 'neutral'
}

export function PaymentsPage() {
  const { user } = useAuth()
  const currency = user?.currency ?? 'USD'
  const [payments, setPayments] = useState<Payment[]>([])
  const [invoices, setInvoices] = useState<InvoiceOption[]>([])
  const [search, setSearch] = useState('')
  const [recordOpen, setRecordOpen] = useState(false)
  const [refundPayment, setRefundPayment] = useState<Payment | null>(null)
  const [invoiceId, setInvoiceId] = useState('')
  const [amount, setAmount] = useState('')
  const [paymentDate, setPaymentDate] = useState('')
  const [requestKey, setRequestKey] = useState(() => crypto.randomUUID())
  const [paymentMethod, setPaymentMethod] = useState('BANK_TRANSFER')
  const [gatewayReference, setGatewayReference] = useState('')
  const [notes, setNotes] = useState('')
  const [refundAmount, setRefundAmount] = useState('')
  const [refundReason, setRefundReason] = useState('')
  const [refundKey, setRefundKey] = useState('')
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [isLoading, setIsLoading] = useState(false)

  const loadPayments = useCallback(async () => {
    const { data } = await api.get<Payment[]>('/payments')
    setPayments(data)
  }, [])

  useEffect(() => {
    Promise.all([api.get<Payment[]>('/payments'), api.get<InvoiceOption[]>('/invoices')])
      .then(([paymentsResponse, invoicesResponse]) => {
        setPayments(paymentsResponse.data)
        setInvoices(invoicesResponse.data)
      })
      .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
  }, [])

  useEffect(() => {
    const refresh = () => {
      void loadPayments().catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
    }
    const interval = window.setInterval(refresh, 15000)
    window.addEventListener('focus', refresh)
    return () => {
      window.clearInterval(interval)
      window.removeEventListener('focus', refresh)
    }
  }, [loadPayments])

  const filteredPayments = useMemo(() => {
    const query = search.trim().toLowerCase()
    if (!query) return payments
    return payments.filter((payment) => (
      String(payment.id).includes(query)
      || (payment.invoiceNumber ?? '').toLowerCase().includes(query)
      || (payment.gatewayReference ?? '').toLowerCase().includes(query)
      || payment.paymentMethod.toLowerCase().includes(query)
      || payment.status.toLowerCase().includes(query)
    ))
  }, [payments, search])

  const metrics = useMemo(() => payments.reduce((result, payment) => {
    if (payment.originalPaymentId !== null) {
      result.totalCollected -= Number(payment.amount)
    } else if (payment.status === 'COMPLETED' || payment.status === 'PARTIAL' || payment.status === 'REFUNDED') {
      result.totalCollected += Number(payment.amount)
    }
    if (payment.status === 'PARTIAL' || payment.status === 'PENDING') result.pending += 1
    if (payment.isAnomaly && payment.status === 'PENDING') result.anomalies += 1
    return result
  }, { totalCollected: 0, pending: 0, anomalies: 0 }), [payments])

  const resetRecord = () => {
    setInvoiceId('')
    setAmount('')
    setPaymentDate('')
    setRequestKey(crypto.randomUUID())
    setPaymentMethod('BANK_TRANSFER')
    setGatewayReference('')
    setNotes('')
  }

  const recordPayment = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (!isPaymentMethod(paymentMethod)) {
      setError('Choose a supported payment method.')
      return
    }
    setError('')
    setMessage('')
    setIsLoading(true)
    try {
      const { data } = await api.post<Payment>('/payments', {
        invoiceId: Number(invoiceId),
        amount,
        paymentMethod,
        paymentDate: paymentDate || null,
        requestKey,
        gatewayReference: gatewayReference.trim() || null,
        notes: notes.trim() || null,
      })
      await loadPayments()
      setMessage(data.isAnomaly
        ? `Payment flagged for review: ${data.anomalyReason ?? 'anomaly detected'}.`
        : 'Payment recorded.')
      setRecordOpen(false)
      resetRecord()
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const issueRefund = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (!refundPayment) return
    setError('')
    setMessage('')
    setIsLoading(true)
    try {
      await api.post(`/payments/${refundPayment.id}/refund`, {
        refundAmount,
        reason: refundReason.trim(),
        requestKey: refundKey,
      })
      await loadPayments()
      setMessage(`Refund issued for payment ${refundPayment.id}.`)
      setRefundPayment(null)
      setRefundAmount('')
      setRefundReason('')
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeading
        title="Payments"
        subtitle="Record invoice payments, monitor collections, and process refunds."
        action={<Button onClick={() => { setError(''); setRecordOpen(true) }}>Record Payment</Button>}
      />
      {error && <Feedback type="error" message={error} />}
      {message && <Feedback type="success" message={message} />}
      <div className="grid gap-4 sm:grid-cols-3">
        <MetricCard label="Total collected" value={money(metrics.totalCollected, currency)} context="Net of recorded refunds" />
        <MetricCard label="Partial / pending" value={metrics.pending} context="Payments not fully settled" />
        <MetricCard label="Flagged anomalies" value={metrics.anomalies} context="Awaiting review" />
      </div>
      <Input
        label="Search payments"
        type="search"
        value={search}
        onChange={(event) => setSearch(event.target.value)}
        placeholder="Search invoice, reference, method, or status"
      />
      {filteredPayments.length === 0 ? (
        <EmptyState
          title={payments.length === 0 ? 'No payments recorded' : 'No matching payments'}
          description={payments.length === 0
            ? 'Record a payment against an invoice to update its balance.'
            : 'Try a different search term.'}
        />
      ) : (
        <DataTable headers={['Date', 'Invoice', 'Method', 'Reference', 'Amount', 'Status', 'Actions']}>
          {filteredPayments.map((payment) => (
            <tr key={payment.id}>
              <td className="px-4 py-3">{new Date(payment.paymentDate).toLocaleDateString()}</td>
              <td className="px-4 py-3">{payment.invoiceNumber ?? '—'}</td>
              <td className="px-4 py-3">{payment.paymentMethod.replace('_', ' ')}</td>
              <td className="px-4 py-3">{payment.gatewayReference ?? '—'}</td>
              <td className="px-4 py-3">{money(payment.amount, currency)}</td>
              <td className="px-4 py-3">
                <Badge status={statusStyle(payment.status)} label={payment.status} />
                {payment.isAnomaly && payment.status === 'PENDING' && (
                  <span className="ml-2"><Badge status="error" label="Flagged" /></span>
                )}
              </td>
              <td className="px-4 py-3">
                {payment.originalPaymentId === null
                  && (payment.status === 'COMPLETED' || payment.status === 'PARTIAL') && (
                    <Button
                      variant="secondary"
                      onClick={() => {
                        setRefundPayment(payment)
                        setRefundAmount(String(payment.amount))
                        setRefundReason('')
                        setRefundKey(crypto.randomUUID())
                        setError('')
                      }}
                    >
                      Record refund
                    </Button>
                  )}
              </td>
            </tr>
          ))}
        </DataTable>
      )}

      <Dialog
        open={recordOpen}
        onOpenChange={(open) => {
          setRecordOpen(open)
          if (!open) resetRecord()
        }}
        title="Record payment"
        description="A payment will update the invoice balance unless it is flagged for review."
      >
        <form className="space-y-4" onSubmit={(event) => void recordPayment(event)}>
          {error && <Feedback type="error" message={error} />}
          <Input
            label="Invoice ID"
            type="number"
            min="1"
            list="payment-invoice-options"
            value={invoiceId}
            onChange={(event) => setInvoiceId(event.target.value)}
            required
          />
          <datalist id="payment-invoice-options">
            {invoices.filter((invoice) => invoice.amountDue > 0
              && ['SENT', 'PARTIALLY_PAID', 'OVERDUE'].includes(invoice.status)).map((invoice) => (
              <option key={invoice.id} value={invoice.id} label={`${invoice.invoiceNumber} — ${invoice.clientName} (${money(invoice.amountDue, currency)} due)`} />
            ))}
          </datalist>
          <Input label="Amount" type="number" min="0.01" step="0.01" value={amount} onChange={(event) => setAmount(event.target.value)} required />
          <Input label="Payment date" type="date" value={paymentDate} onChange={(event) => setPaymentDate(event.target.value)} />
          <Input
            label="Payment method"
            list="payment-method-options"
            value={paymentMethod}
            onChange={(event) => {
              setPaymentMethod(event.target.value)
            }}
            required
          />
          <datalist id="payment-method-options">{paymentMethods.map((method) => <option key={method} value={method} />)}</datalist>
          <Input label="Payment reference (optional)" value={gatewayReference} onChange={(event) => setGatewayReference(event.target.value)} maxLength={255} />
          <Input label="Notes" value={notes} onChange={(event) => setNotes(event.target.value)} maxLength={10000} />
          <div className="flex justify-end gap-3">
            <Button type="button" variant="secondary" onClick={() => setRecordOpen(false)}>Cancel</Button>
            <Button type="submit" isLoading={isLoading}>Record payment</Button>
          </div>
        </form>
      </Dialog>

      <Dialog
        open={refundPayment !== null}
        onOpenChange={(open) => { if (!open) setRefundPayment(null) }}
        title="Record confirmed refund"
        description={refundPayment ? `Record money already returned for payment ${refundPayment.id}.` : ''}
      >
        <form className="space-y-4" onSubmit={(event) => void issueRefund(event)}>
          {error && <Feedback type="error" message={error} />}
          <Input label="Refund amount" type="number" min="0.01" step="0.01" value={refundAmount} onChange={(event) => setRefundAmount(event.target.value)} required />
          <Input label="Refund reason" value={refundReason} onChange={(event) => setRefundReason(event.target.value)} required maxLength={500} />
          <div className="flex justify-end gap-3">
            <Button type="button" variant="secondary" onClick={() => setRefundPayment(null)}>Cancel</Button>
            <Button type="submit" isLoading={isLoading}>Record refund</Button>
          </div>
        </form>
      </Dialog>
    </div>
  )
}
