/**
 * Client Portal Page component/module.
 * Props are declared by the component types in this module.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useEffect, useState } from 'react'
import { Badge, Button, Callout, DataTable, Dialog, EmptyState, Feedback, MetricCard, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../../billing/utils'
import { AiQueryAssistant } from '../components/AiQueryAssistant'
import type { PortalDashboard } from '../types'
import { ClientBankSlips } from '../../payment/components/ClientBankSlips'
import { PayHereCheckout } from '../../payment/components/PayHereCheckout'

interface CheckoutResponse {
  gatewayReference: string
  provider: 'STRIPE' | 'PAYPAL'
  amount: number
  currency: string | null
  demo: boolean
}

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
  const [checkout, setCheckout] = useState<CheckoutResponse | null>(null)
  const [checkoutProvider, setCheckoutProvider] = useState<'STRIPE' | 'PAYPAL'>('STRIPE')
  const [loadingInvoice, setLoadingInvoice] = useState<number | null>(null)

  useEffect(() => {
    api.get<PortalDashboard>('/portal/dashboard')
      .then(({ data }) => setDashboard(data))
      .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
  }, [])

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

  const startCheckout = async (invoiceId: number) => {
    setError('')
    setLoadingInvoice(invoiceId)
    try {
      const { data } = await api.post<CheckoutResponse>(`/portal/invoices/${invoiceId}/checkout`, {
        provider: checkoutProvider,
      })
      setCheckout(data)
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
      {error && <Feedback type="error" message={error} />}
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
            <h2 className="font-semibold text-text">Your invoices</h2>
            {dashboard.demoCheckoutEnabled && <label className="flex max-w-xs flex-col gap-1.5 text-sm font-medium text-text">
              Demo payment provider
              <select value={checkoutProvider} onChange={(event) => setCheckoutProvider(event.target.value as 'STRIPE' | 'PAYPAL')}
                className="h-[45px] rounded-input border border-border bg-surface px-3.5 text-sm">
                <option value="STRIPE">Stripe</option>
                <option value="PAYPAL">PayPal</option>
              </select>
            </label>}
            {dashboard.invoices.length
              ? <DataTable headers={['Invoice', 'Issued', 'Due date', 'Status', 'Total', 'Balance', 'Actions']}>
                {dashboard.invoices.map((invoice) => {
                  const canPay = dashboard.demoCheckoutEnabled && invoice.amountDue > 0
                    && ['SENT', 'PARTIALLY_PAID', 'OVERDUE'].includes(invoice.status)
 const canPayHere =
    import.meta.env.VITE_PAYHERE_ENABLED === 'true'
    && invoice.amountDue > 0
    && ['SENT', 'PARTIALLY_PAID', 'OVERDUE'].includes(invoice.status)
    && ['LKR', 'USD'].includes(invoice.currency ?? currency)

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
                          <Button variant="secondary" className="h-9 px-3" onClick={() => void downloadPdf(invoice.id)}>PDF</Button>
                          {canPay && <Button className="h-9 px-3" isLoading={loadingInvoice === invoice.id}
                            onClick={() => void startCheckout(invoice.id)}>Demo checkout</Button>}{canPayHere && (
  <PayHereCheckout invoiceId={invoice.id} />
)}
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
                      <Button variant="secondary" onClick={() => void downloadReceipt(payment.id)}>PDF receipt</Button>
                    </td>
                  </tr>
                ))}
              </DataTable>
              : <EmptyState title="No payments recorded" description="Payments against your invoices will appear here." />}
          </section>

          <ClientBankSlips invoices={dashboard.invoices} />

          <AiQueryAssistant />
        </>
      )}

      <Dialog open={checkout !== null} onOpenChange={(open) => { if (!open) setCheckout(null) }}
        title="Demo checkout" description="This preview shows the checkout amount. Your balance stays the same.">
        {checkout && (
          <div className="space-y-4">
            <Callout title={`${checkout.provider} demo`}>
              Amount: {money(checkout.amount, checkout.currency ?? currency)}. Reference: {checkout.gatewayReference}.
            </Callout>
            <Button variant="secondary" onClick={() => setCheckout(null)}>Close</Button>
          </div>
        )}
      </Dialog>
    </div>
  )
}
