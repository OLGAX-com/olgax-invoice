/**
 * Client Portal Page component/module.
 * Props are declared by the component types in this module.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useEffect, useState } from 'react'
import { Badge, Button, DataTable, Dialog, EmptyState, Feedback, Input, MetricCard, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../../billing/utils'
import { AiQueryAssistant } from '../components/AiQueryAssistant'
import type { PortalDashboard } from '../types'

function invoiceStatus(status: string): 'success' | 'warning' | 'error' | 'neutral' {
  if (status === 'PAID') return 'success'
  if (status === 'OVERDUE') return 'error'
  if (status === 'PARTIALLY_PAID') return 'warning'
  return 'neutral'
}

export function ClientPortalPage() {
  const { user } = useAuth()
  const currency = user?.currency ?? 'USD'
  const [dashboard, setDashboard] = useState<PortalDashboard | null>(null)
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [checkoutInvoice, setCheckoutInvoice] = useState<PortalDashboard['invoices'][number] | null>(null)
  const [paymentOption, setPaymentOption] = useState<'FULL' | 'PARTIAL'>('FULL')
  const [paymentAmount, setPaymentAmount] = useState('')
  const [paymentMethod, setPaymentMethod] = useState<'STRIPE' | 'BANK_TRANSFER'>('STRIPE')
  const [checkoutError, setCheckoutError] = useState('')
  const [loadingInvoice, setLoadingInvoice] = useState<number | null>(null)

  const loadDashboard = async () => {
    try {
      const { data } = await api.get<PortalDashboard>('/portal/dashboard', { params: { _: Date.now() } })
      setDashboard(data)
      setError('')
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    }
  }

  useEffect(() => {
    void Promise.resolve().then(loadDashboard)
    const interval = window.setInterval(() => void loadDashboard(), 15000)
    const refreshOnFocus = () => void loadDashboard()
    window.addEventListener('focus', refreshOnFocus)
    return () => {
      window.clearInterval(interval)
      window.removeEventListener('focus', refreshOnFocus)
    }
  }, [])

  const decideQuotation = async (quotationId: number, accepted: boolean) => {
    setError('')
    try {
      await api.post(`/portal/quotations/${quotationId}/${accepted ? 'accept' : 'reject'}`)
      await loadDashboard()
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    }
  }

  const handleDownloadPdf = async (invoiceId: number, invoiceNumber: string) => {
    setError('')
    try {
      const { data } = await api.get<Blob>(`/portal/invoices/${invoiceId}/pdf`, { responseType: 'blob' })
      const url = URL.createObjectURL(data)
      const link = document.createElement('a')
      link.href = url
      link.download = `invoice-${invoiceNumber}.pdf`
      link.click()
      window.setTimeout(() => URL.revokeObjectURL(url), 1000)
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    }
  }

  const openCheckout = (invoice: PortalDashboard['invoices'][number]) => {
    setCheckoutInvoice(invoice)
    setPaymentOption('FULL')
    setPaymentAmount(invoice.amountDue.toString())
    setPaymentMethod('STRIPE')
    setCheckoutError('')
  }

  const closeCheckout = (open: boolean) => {
    if (!open && loadingInvoice === null) {
      setCheckoutInvoice(null)
      setCheckoutError('')
    }
  }

  const payInvoice = async () => {
    if (!checkoutInvoice) return
    const amount = paymentOption === 'FULL' ? checkoutInvoice.amountDue : Number(paymentAmount)
    if (!Number.isFinite(amount) || amount <= 0 || amount > checkoutInvoice.amountDue) {
      setCheckoutError(`Enter an amount greater than 0 and no more than ${money(checkoutInvoice.amountDue, checkoutInvoice.currency ?? currency)}.`)
      return
    }

    setCheckoutError('')
    setSuccess('')
    setLoadingInvoice(checkoutInvoice.id)
    try {
      await api.post(`/portal/invoices/${checkoutInvoice.id}/pay`, {
        amount,
        paymentMethod,
      })
      setCheckoutInvoice(null)
      setSuccess(`Payment of ${money(amount, checkoutInvoice.currency ?? currency)} was recorded.`)
      await loadDashboard()
    } catch (requestError: unknown) {
      setCheckoutError(billingErrorMessage(requestError))
    } finally {
      setLoadingInvoice(null)
    }
  }

  const downloadReceipt = async (paymentId: number) => {
    setError('')
    try {
      const { data } = await api.get<Blob>(`/portal/payments/${paymentId}/receipt`, { responseType: 'blob' })
      const url = URL.createObjectURL(data)
      const link = document.createElement('a')
      link.href = url
      link.download = `receipt-${paymentId}.pdf`
      link.click()
      URL.revokeObjectURL(url)
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeading title={`Welcome, ${dashboard?.clientName ?? user?.fullName ?? 'Client'}`}
        subtitle="Your invoices, payments, and account assistant." />
      <div className="flex justify-end"><Button variant="secondary" onClick={() => void loadDashboard()}>Refresh</Button></div>
      {error && <Feedback type="error" message={error} />}
      {success && <Feedback type="success" message={success} />}
      {!dashboard && !error && <p className="text-sm text-muted">Loading your portal...</p>}
      {dashboard && (
        <>
          {dashboard.balances.map((balance) => (
            <div key={balance.currency ?? 'unspecified'} className="grid gap-4 sm:grid-cols-3">
              <MetricCard label="Total invoiced" value={money(balance.invoiced, balance.currency ?? currency)} />
              <MetricCard label="Total paid" value={money(balance.paid, balance.currency ?? currency)} />
              <MetricCard label="Outstanding balance" value={money(balance.outstanding, balance.currency ?? currency)} />
            </div>
          ))}

          <section className="space-y-3">
            <h2 className="font-semibold text-text">Quotations</h2>
            {dashboard.quotations.length
              ? <DataTable headers={['Quotation', 'Issued', 'Valid until', 'Status', 'Total', 'Actions']}>
                {dashboard.quotations.map((quotation) => (
                  <tr key={quotation.id}>
                    <td className="px-4 py-3 font-medium">{quotation.quotationNumber}</td>
                    <td className="px-4 py-3">{quotation.issueDate}</td>
                    <td className="px-4 py-3">{quotation.validUntil ?? '—'}</td>
                    <td className="px-4 py-3"><Badge status={quotation.status === 'ACCEPTED' ? 'success' : quotation.status === 'REJECTED' ? 'error' : 'warning'} label={quotation.status} /></td>
                    <td className="px-4 py-3">{money(quotation.grandTotal, quotation.currency ?? currency)}</td>
                    <td className="px-4 py-3">
                      {quotation.status === 'SENT' ? <div className="flex gap-2">
                        <Button className="h-9 px-3" onClick={() => void decideQuotation(quotation.id, true)}>Accept</Button>
                        <Button variant="destructive" className="h-9 px-3" onClick={() => void decideQuotation(quotation.id, false)}>Reject</Button>
                      </div> : '—'}
                    </td>
                  </tr>
                ))}
              </DataTable>
              : <EmptyState title="No quotations" description="Sent quotations for your account will appear here." />}
          </section>

          <section className="space-y-3">
            <h2 className="font-semibold text-text">Your invoices</h2>
            {dashboard.invoices.length
              ? <DataTable headers={['Invoice', 'Issued', 'Due date', 'Status', 'Total', 'Balance', 'Actions']}>
                {dashboard.invoices.map((invoice) => {
                  const canPay = invoice.amountDue > 0
                    && ['SENT', 'ISSUED', 'PARTIALLY_PAID', 'OVERDUE'].includes(invoice.status)
                  return (
                    <tr key={invoice.id}>
                      <td className="px-4 py-3 font-medium">{invoice.invoiceNumber}</td>
                      <td className="px-4 py-3 whitespace-nowrap">{invoice.issueDate}</td>
                      <td className="px-4 py-3 whitespace-nowrap">{invoice.dueDate}</td>
                      <td className="px-4 py-3"><Badge status={invoiceStatus(invoice.status)} label={invoice.status} /></td>
                      <td className="px-4 py-3">{money(invoice.grandTotal, invoice.currency ?? currency)}</td>
                      <td className="px-4 py-3">{money(invoice.amountDue, invoice.currency ?? currency)}</td>
                      <td className="px-4 py-3">
                        <div className="flex flex-wrap gap-2">
                          {invoice.status !== 'CANCELLED' && (
                            <Button variant="secondary" className="h-9 px-3"
                              onClick={() => void handleDownloadPdf(invoice.id, invoice.invoiceNumber)}>PDF</Button>
                          )}
                          {canPay && <Button className="h-9 px-3" isLoading={loadingInvoice === invoice.id}
                            onClick={() => openCheckout(invoice)}>Pay Now</Button>}
                        </div>
                      </td>
                    </tr>
                  )
                })}
              </DataTable>
              : <EmptyState title="No invoices yet" description="Invoices issued to your account will appear here." />}
          </section>

          <section className="space-y-3">
            <h2 className="font-semibold text-text">Payment history</h2>
            {dashboard.payments.length
              ? <DataTable headers={['Invoice', 'Date', 'Method', 'Status', 'Amount', 'Receipt']}>
                {dashboard.payments.map((payment) => (
                  <tr key={payment.id}>
                    <td className="px-4 py-3 font-medium">{payment.invoiceNumber}</td>
                    <td className="px-4 py-3">{new Date(payment.paymentDate).toLocaleString()}</td>
                    <td className="px-4 py-3">{payment.paymentMethod.replaceAll('_', ' ')}</td>
                    <td className="px-4 py-3"><Badge
                      status={payment.status === 'COMPLETED' ? 'success' : payment.status === 'PENDING' ? 'warning' : 'neutral'}
                      label={payment.status} /></td>
                    <td className="px-4 py-3">{money(payment.amount, payment.currency ?? currency)}</td>
                    <td className="px-4 py-3">
                      {['COMPLETED', 'PARTIAL'].includes(payment.status) && (
                        <Button variant="secondary" onClick={() => void downloadReceipt(payment.id)}>PDF receipt</Button>
                      )}
                    </td>
                  </tr>
                ))}
              </DataTable>
              : <EmptyState title="No payments recorded" description="Payments against your invoices will appear here." />}
          </section>

          <AiQueryAssistant />
        </>
      )}
      <Dialog
        open={checkoutInvoice !== null}
        onOpenChange={closeCheckout}
        title={checkoutInvoice ? `Pay Invoice ${checkoutInvoice.invoiceNumber}` : 'Pay Invoice'}
        description="Review the balance and choose how much to pay."
      >
        {checkoutInvoice && (
          <div className="space-y-5">
            <div className="flex justify-start">
              <Badge status="warning" label="Demo / Sandbox Checkout" />
            </div>
            <dl className="grid gap-3 rounded-input border border-border bg-canvas p-4 text-sm sm:grid-cols-3">
              <div>
                <dt className="text-muted">Total Invoice Amount</dt>
                <dd className="mt-1 font-semibold text-text">
                  {money(checkoutInvoice.grandTotal, checkoutInvoice.currency ?? currency)}
                </dd>
              </div>
              <div>
                <dt className="text-muted">Already Paid</dt>
                <dd className="mt-1 font-semibold text-text">
                  {money(checkoutInvoice.amountPaid, checkoutInvoice.currency ?? currency)}
                </dd>
              </div>
              <div>
                <dt className="text-muted">Remaining Balance Due</dt>
                <dd className="mt-1 font-semibold text-[#062356]">
                  {money(checkoutInvoice.amountDue, checkoutInvoice.currency ?? currency)}
                </dd>
              </div>
            </dl>

            <fieldset className="space-y-2">
              <legend className="mb-2 text-sm font-semibold text-text">Payment Option</legend>
              <label className="flex cursor-pointer items-start gap-3 rounded-input border border-border p-3">
                <input type="radio" name="payment-option" checked={paymentOption === 'FULL'}
                  onChange={() => setPaymentOption('FULL')} className="mt-1 accent-[#062356]" />
                <span>
                  <span className="block text-sm font-medium text-text">Pay Full Balance</span>
                  <span className="text-sm text-muted">{money(checkoutInvoice.amountDue, checkoutInvoice.currency ?? currency)}</span>
                </span>
              </label>
              <label className="flex cursor-pointer items-start gap-3 rounded-input border border-border p-3">
                <input type="radio" name="payment-option" checked={paymentOption === 'PARTIAL'}
                  onChange={() => {
                    setPaymentOption('PARTIAL')
                    setPaymentAmount('')
                  }} className="mt-1 accent-[#062356]" />
                <span className="text-sm font-medium text-text">Pay Partial Amount</span>
              </label>
              {paymentOption === 'PARTIAL' && (
                <Input label="Payment amount" type="number" min="0.01" max={checkoutInvoice.amountDue} step="0.01"
                  value={paymentAmount} onChange={(event) => setPaymentAmount(event.target.value)}
                  helperText={`Maximum: ${money(checkoutInvoice.amountDue, checkoutInvoice.currency ?? currency)}`} />
              )}
            </fieldset>

            <fieldset className="space-y-2">
              <legend className="mb-2 text-sm font-semibold text-text">Payment Method</legend>
              <label className="flex cursor-pointer items-start gap-3 rounded-input border border-border p-3">
                <input type="radio" name="payment-method" checked={paymentMethod === 'STRIPE'}
                  onChange={() => setPaymentMethod('STRIPE')} className="mt-1 accent-[#062356]" />
                <span className="text-sm text-text">Credit / Debit Card (Demo Gateway)</span>
              </label>
              <label className="flex cursor-pointer items-start gap-3 rounded-input border border-border p-3">
                <input type="radio" name="payment-method" checked={paymentMethod === 'BANK_TRANSFER'}
                  onChange={() => setPaymentMethod('BANK_TRANSFER')} className="mt-1 accent-[#062356]" />
                <span className="text-sm text-text">Online Bank Transfer</span>
              </label>
            </fieldset>

            {checkoutError && <Feedback type="error" message={checkoutError} />}
            <div className="flex justify-end gap-3">
              <Button variant="secondary" onClick={() => closeCheckout(false)} disabled={loadingInvoice !== null}>
                Cancel
              </Button>
              <Button
                className="bg-[#FACC15] font-semibold text-[#062356] hover:bg-[#EAB308]"
                isLoading={loadingInvoice === checkoutInvoice.id}
                loadingText="Processing..."
                onClick={() => void payInvoice()}
              >
                Confirm Payment
              </Button>
            </div>
          </div>
        )}
      </Dialog>
    </div>
  )
}
