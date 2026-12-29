/**
 * Client Portal Page component/module.
 * Props are declared by the component types in this module.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useEffect, useState } from 'react'
import { Badge, Button, DataTable, EmptyState, Feedback, MetricCard, SectionHeading } from '../../../components/ui'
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
  const [checkoutProvider, setCheckoutProvider] = useState<'STRIPE' | 'PAYPAL'>('STRIPE')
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

  const downloadPdf = async (invoiceId: number) => {
    setError('')
    try {
      const { data } = await api.get<Blob>(`/portal/invoices/${invoiceId}/pdf`, { responseType: 'blob' })
      const url = URL.createObjectURL(data)
      const link = document.createElement('a')
      link.href = url
      link.download = `invoice-${invoiceId}.pdf`
      link.click()
      URL.revokeObjectURL(url)
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    }
  }

  const payInvoice = async (invoiceId: number) => {
    setError('')
    setSuccess('')
    setLoadingInvoice(invoiceId)
    try {
      await api.post(`/portal/invoices/${invoiceId}/pay`, {
        provider: checkoutProvider,
      })
      setSuccess('Payment completed. Your invoice balance and payment history have been updated.')
      await loadDashboard()
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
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
          <section className="rounded-card border border-border bg-surface p-5">
            <div className="flex items-center justify-between">
              <h2 className="font-semibold text-text">Notifications</h2>
              <Badge status={dashboard.notifications.some((notification) => !notification.isRead) ? 'warning' : 'success'}
                label={`${dashboard.notifications.filter((notification) => !notification.isRead).length} unread`} />
            </div>
            {dashboard.notifications.length ? (
              <div className="mt-3 space-y-2">
                {dashboard.notifications.map((notification) => (
                  <div key={notification.id} className="rounded-input border border-border bg-canvas px-4 py-3">
                    <p className="font-medium text-text">{notification.title}</p>
                    <p className="mt-1 text-sm text-muted">{notification.message}</p>
                  </div>
                ))}
              </div>
            ) : <p className="mt-3 text-sm text-muted">No notifications yet.</p>}
          </section>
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
            {dashboard.demoCheckoutEnabled && <label className="flex max-w-xs flex-col gap-1.5 text-sm font-medium text-text">
              Demo payment provider
              <select value={checkoutProvider} onChange={(event) => setCheckoutProvider(event.target.value as 'STRIPE' | 'PAYPAL')}
                className="h-[45px] rounded-input border border-border bg-surface px-3.5 text-sm">
                <option value="STRIPE">Stripe demo</option>
                <option value="PAYPAL">PayPal demo</option>
              </select>
            </label>}
            {dashboard.invoices.length
              ? <DataTable headers={['Invoice', 'Issued', 'Due date', 'Status', 'Total', 'Balance', 'Actions']}>
                {dashboard.invoices.map((invoice) => {
                  const canPay = dashboard.demoCheckoutEnabled && invoice.amountDue > 0
                    && ['SENT', 'PARTIALLY_PAID', 'OVERDUE'].includes(invoice.status)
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
                            <Button variant="secondary" className="h-9 px-3" onClick={() => void downloadPdf(invoice.id)}>PDF</Button>
                          )}
                          {canPay && <Button className="h-9 px-3" isLoading={loadingInvoice === invoice.id}
                            onClick={() => void payInvoice(invoice.id)}>Pay balance</Button>}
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

    </div>
  )
}
