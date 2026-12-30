
import { useEffect, useState } from 'react'
import {
  Badge,
  Button,
  Callout,
  Dialog,
  EmptyState,
  Feedback,
  SectionHeading,
} from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../../billing/utils'
import { ClientBankSlips } from '../../payment/components/ClientBankSlips'
import { PayHereCheckout } from '../../payment/components/PayHereCheckout'
import { AiQueryAssistant } from '../components/AiQueryAssistant'
import type { PortalDashboard } from '../types'

interface CheckoutResponse {
  gatewayReference: string
  provider: 'STRIPE' | 'PAYPAL'
  amount: number
  currency: string | null
  demo: boolean
  checkoutUrl?: string | null
}

function invoiceStatus(status: string): 'success' | 'warning' | 'error' | 'neutral' {
  if (status === 'PAID') return 'success'
  if (status === 'OVERDUE') return 'error'
  if (status === 'PARTIALLY_PAID') return 'warning'
  return 'neutral'
}

function paymentStatusColor(status: string) {
  if (status === 'COMPLETED') return 'border-emerald-200 bg-emerald-50 text-emerald-700'
  if (status === 'PARTIAL') return 'border-blue-200 bg-blue-50 text-blue-700'
  if (status === 'PENDING') return 'border-amber-200 bg-amber-50 text-amber-700'
  if (status === 'FAILED' || status === 'CANCELLED') return 'border-red-200 bg-red-50 text-red-700'
  return 'border-border bg-background text-muted'
}

function readableStatus(status: string) {
  return status.replaceAll('_', ' ').toLowerCase()
    .replace(/\b\w/g, (letter) => letter.toUpperCase())
}

function formatDate(value: string) {
  if (!value) return '—'

  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value

  return date.toLocaleDateString(undefined, {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
  })
}

export function ClientPortalPage() {
  const { user } = useAuth()
  const currency = user?.currency ?? 'USD'

  const [dashboard, setDashboard] = useState<PortalDashboard | null>(null)
  const [error, setError] = useState('')
  const [checkout, setCheckout] = useState<CheckoutResponse | null>(null)
  const [checkoutProvider, setCheckoutProvider] = useState<'STRIPE' | 'PAYPAL'>('STRIPE')
  const [loadingInvoice, setLoadingInvoice] = useState<number | null>(null)
  const [loadingReceipt, setLoadingReceipt] = useState<number | null>(null)

  useEffect(() => {
    api.get<PortalDashboard>('/portal/dashboard')
      .then(({ data }) => setDashboard(data))
      .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
  }, [])

  const downloadPdf = async (invoiceId: number) => {
    setError('')

    try {
      const { data } = await api.get<Blob>(
        `/portal/invoices/${invoiceId}/pdf`,
        { responseType: 'blob' },
      )

      const url = URL.createObjectURL(data)
      const link = document.createElement('a')
      link.href = url
      link.download = `invoice-${invoiceId}.pdf`
      document.body.appendChild(link)
      link.click()
      link.remove()
      URL.revokeObjectURL(url)
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    }
  }

  const downloadReceipt = async (paymentId: number) => {
    setError('')
    setLoadingReceipt(paymentId)

    try {
      const { data } = await api.get<Blob>(
        `/portal/payments/${paymentId}/receipt`,
        { responseType: 'blob' },
      )

      const url = URL.createObjectURL(data)
      const link = document.createElement('a')
      link.href = url
      link.download = `payment-receipt-${paymentId}.pdf`
      document.body.appendChild(link)
      link.click()
      link.remove()
      URL.revokeObjectURL(url)
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    } finally {
      setLoadingReceipt(null)
    }
  }

  const startCheckout = async (invoiceId: number) => {
    setError('')
    setLoadingInvoice(invoiceId)

    try {
      const { data } = await api.post<CheckoutResponse>(
        `/portal/invoices/${invoiceId}/checkout`,
        { provider: checkoutProvider },
      )

      setCheckout(data)
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    } finally {
      setLoadingInvoice(null)
    }
  }

  const clientName = dashboard?.clientName ?? user?.fullName ?? 'Client'

  const outstandingInvoices = dashboard?.invoices.filter(
    (invoice) => invoice.amountDue > 0,
  ) ?? []

  const sortedInvoices = dashboard
    ? [...dashboard.invoices].sort((a, b) => {
        const aOutstanding = a.amountDue > 0 ? 1 : 0
        const bOutstanding = b.amountDue > 0 ? 1 : 0
        return bOutstanding - aOutstanding
      })
    : []

  return (
    <div className="space-y-5">
      <section className="relative isolate overflow-hidden rounded-2xl border border-primary/15 bg-gradient-to-br from-primary/[0.08] via-surface to-surface px-5 py-5 shadow-sm sm:px-6">
        <div className="relative z-10 max-w-2xl space-y-2">
          <Badge status="success" label="YOUR CLIENT PORTAL" />

          <h1 className="text-2xl font-bold tracking-tight text-text">
            Hello, {clientName}!
          </h1>

          <p className="max-w-xl text-sm leading-5 text-muted">
            Welcome to your account. Manage invoices, track payments
            and get assistance whenever you need it.
          </p>

          {dashboard && (
            <div className="flex flex-wrap gap-2 pt-1">
              <span className="rounded-full border border-primary/15 bg-surface px-3 py-1.5 text-xs font-semibold text-text">
                {dashboard.invoices.length} invoices
              </span>

              <span className="rounded-full border border-primary/15 bg-surface px-3 py-1.5 text-xs font-semibold text-text">
                {dashboard.payments.length} payments
              </span>
            </div>
          )}
        </div>

        <div className="pointer-events-none absolute -right-12 -top-16 h-56 w-56 rounded-full bg-primary/[0.06]" />
        <div className="pointer-events-none absolute -bottom-24 right-24 h-40 w-40 rounded-full bg-primary/[0.05]" />
      </section>

      {error && <Feedback type="error" message={error} />}

      {!dashboard && !error && (
        <div className="rounded-2xl border border-border bg-surface p-8 text-center shadow-sm">
          <div className="mx-auto mb-3 h-8 w-8 animate-spin rounded-full border-2 border-border border-t-primary" />
          <p className="font-medium text-text">Loading your account...</p>
          <p className="mt-1 text-sm text-muted">
            Please wait while we retrieve your financial information.
          </p>
        </div>
      )}

      {dashboard && (
        <div className="grid grid-cols-1 items-start gap-5 xl:grid-cols-[minmax(0,1.7fr)_minmax(290px,0.85fr)]">
          <div className="min-w-0 space-y-5">
            <section className="space-y-3">
              <SectionHeading
                title="Your account summary"
                subtitle="A quick overview of your financial activity."
              />

              {(dashboard.balances ?? []).length > 0 ? (
                <div className="space-y-3">
                  {dashboard.balances.map((balance) => (
                    <div
                      key={balance.currency ?? 'unspecified'}
                      className="grid gap-3 sm:grid-cols-3"
                    >
                      <div className="rounded-xl border border-primary/20 bg-surface p-4 shadow-sm">
                        <p className="text-xs font-semibold text-muted">
                          Total invoiced
                        </p>
                        <p className="mt-3 text-xl font-bold tracking-tight text-text">
                          {money(balance.invoiced, balance.currency ?? currency)}
                        </p>
                      </div>

                      <div className="rounded-xl border border-success/25 bg-surface p-4 shadow-sm">
                        <p className="text-xs font-semibold text-muted">
                          Total paid
                        </p>
                        <p className="mt-3 text-xl font-bold tracking-tight text-text">
                          {money(balance.paid, balance.currency ?? currency)}
                        </p>
                      </div>

                      <div className="rounded-xl border border-warning/30 bg-surface p-4 shadow-sm">
                        <p className="text-xs font-semibold text-muted">
                          Remaining balance
                        </p>
                        <p className="mt-3 text-xl font-bold tracking-tight text-text">
                          {money(balance.outstanding, balance.currency ?? currency)}
                        </p>
                      </div>
                    </div>
                  ))}
                </div>
              ) : (
                <div className="grid gap-3 sm:grid-cols-3">
                  <div className="rounded-xl border border-primary/20 bg-surface p-4 shadow-sm">
                    <p className="text-xs font-semibold text-muted">Total invoiced</p>
                    <p className="mt-3 text-xl font-bold text-text">
                      {money(dashboard.totalInvoiced, currency)}
                    </p>
                  </div>

                  <div className="rounded-xl border border-success/25 bg-surface p-4 shadow-sm">
                    <p className="text-xs font-semibold text-muted">Total paid</p>
                    <p className="mt-3 text-xl font-bold text-text">
                      {money(dashboard.totalPaid, currency)}
                    </p>
                  </div>

                  <div className="rounded-xl border border-warning/30 bg-surface p-4 shadow-sm">
                    <p className="text-xs font-semibold text-muted">Remaining balance</p>
                    <p className="mt-3 text-xl font-bold text-text">
                      {money(dashboard.outstandingBalance, currency)}
                    </p>
                  </div>
                </div>
              )}

              <p className="text-xs text-muted">
                {outstandingInvoices.length} outstanding invoices
              </p>
            </section>

            <section className="min-w-0 space-y-3">
              <div className="flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-between">
                <SectionHeading
                  title="Your invoices"
                  subtitle="Review invoices and manage outstanding payments."
                />

                <span className="w-fit rounded-full border border-border bg-surface px-3 py-1 text-xs font-semibold text-muted">
                  {dashboard.invoices.length} total
                </span>
              </div>

              {dashboard.demoCheckoutEnabled && (
                <div className="flex flex-col gap-2 rounded-xl border border-border bg-surface p-3 shadow-sm sm:flex-row sm:items-center sm:justify-between">
                  <div>
                    <p className="text-sm font-bold text-text">
                      Demo payment provider
                    </p>
                    <p className="text-xs text-muted">
                      Choose a provider for test checkout.
                    </p>
                  </div>

                  <select
                    value={checkoutProvider}
                    onChange={(event) =>
                      setCheckoutProvider(event.target.value as 'STRIPE' | 'PAYPAL')
                    }
                    className="h-9 w-full rounded-lg border border-border bg-background px-3 text-sm font-semibold text-text outline-none transition focus:border-primary focus:ring-2 focus:ring-primary/10 sm:w-40"
                  >
                    <option value="STRIPE">Stripe</option>
                    <option value="PAYPAL">PayPal</option>
                  </select>
                </div>
              )}

              {sortedInvoices.length ? (
                <div className="space-y-3">
                  {sortedInvoices.map((invoice) => {
                    const canPay = dashboard.demoCheckoutEnabled
                      && invoice.amountDue > 0
                      && ['SENT', 'PARTIALLY_PAID', 'OVERDUE'].includes(invoice.status)

                    const canPayHere =
                      import.meta.env.VITE_PAYHERE_ENABLED === 'true'
                      && invoice.amountDue > 0
                      && ['SENT', 'PARTIALLY_PAID', 'OVERDUE'].includes(invoice.status)
                      && ['LKR', 'USD'].includes(invoice.currency ?? currency)

                    return (
                      <article
                        key={invoice.id}
                        className="group relative overflow-hidden rounded-xl border border-border bg-surface p-4 shadow-sm transition-all duration-200 hover:border-primary/40 hover:shadow-md"
                      >
                        <div className="absolute inset-y-0 left-0 w-1 bg-primary/0 transition-colors group-hover:bg-primary" />

                        <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                          <div className="min-w-0 space-y-2">
                            <div className="flex flex-wrap items-center gap-2">
                              <h3 className="text-sm font-bold text-text">
                                {invoice.invoiceNumber}
                              </h3>

                              <Badge
                                status={invoiceStatus(invoice.status)}
                                label={readableStatus(invoice.status)}
                              />
                            </div>

                            <div className="flex flex-wrap gap-x-4 gap-y-1 text-xs text-muted">
                              <span>Issued: {formatDate(invoice.issueDate)}</span>
                              <span>Due: {formatDate(invoice.dueDate)}</span>
                            </div>
                          </div>

                          <div className="rounded-lg bg-background px-3 py-2 sm:min-w-32 sm:text-right">
                            <p className="text-xs font-medium text-muted">
                              Invoice total
                            </p>
                            <p className="mt-0.5 text-lg font-bold tracking-tight text-text">
                              {money(invoice.grandTotal, invoice.currency ?? currency)}
                            </p>
                          </div>
                        </div>

                        <div className="my-3 border-t border-dashed border-border" />

                        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
                          <div>
                            <p className="text-xs font-medium text-muted">
                              Remaining balance
                            </p>

                            <p className={`mt-0.5 text-base font-bold ${
                              invoice.amountDue > 0
                                ? 'text-warning'
                                : 'text-success'
                            }`}>
                              {money(invoice.amountDue, invoice.currency ?? currency)}
                            </p>
                          </div>

                          <div className="flex flex-wrap gap-2">
                            <Button
                              variant="secondary"
                              className="h-9 rounded-lg border-border px-3 text-xs"
                              onClick={() => void downloadPdf(invoice.id)}
                            >
                              Download PDF
                            </Button>

                            {canPay && (
                              <Button
                                className="h-9 rounded-lg px-4 text-xs"
                                isLoading={loadingInvoice === invoice.id}
                                onClick={() => void startCheckout(invoice.id)}
                              >
                                Demo checkout
                              </Button>
                            )}

                            {canPayHere && (
                              <PayHereCheckout invoiceId={invoice.id} />
                            )}
                          </div>
                        </div>
                      </article>
                    )
                  })}
                </div>
              ) : (
                <div className="rounded-xl border border-dashed border-border bg-surface p-6">
                  <EmptyState
                    title="No invoices yet"
                    description="Invoices issued to your account will appear here."
                  />
                </div>
              )}
            </section>

            <section className="min-w-0 space-y-3">
              <div className="flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-between">
                <SectionHeading
                  title="Payment history"
                  subtitle="View transactions and download payment receipts."
                />

                <span className="w-fit rounded-full border border-border bg-surface px-3 py-1 text-xs font-semibold text-muted">
                  {dashboard.payments.length} transactions
                </span>
              </div>

              <div className="overflow-hidden rounded-xl border border-border bg-surface shadow-sm">
                {dashboard.payments.length ? (
                  <table className="w-full table-fixed border-collapse text-left">
                    <thead>
                      <tr className="border-b border-border bg-background">
                        <th className="w-[19%] px-2 py-2.5 text-[10px] font-bold uppercase tracking-wide text-muted sm:px-3">
                          Invoice
                        </th>
                        <th className="w-[18%] px-1.5 py-2.5 text-[10px] font-bold uppercase tracking-wide text-muted sm:px-2">
                          Date
                        </th>
                        <th className="w-[17%] px-1.5 py-2.5 text-[10px] font-bold uppercase tracking-wide text-muted sm:px-2">
                          Method
                        </th>
                        <th className="w-[17%] px-1.5 py-2.5 text-[10px] font-bold uppercase tracking-wide text-muted sm:px-2">
                          Status
                        </th>
                        <th className="w-[16%] px-1.5 py-2.5 text-right text-[10px] font-bold uppercase tracking-wide text-muted sm:px-2">
                          Amount
                        </th>
                        <th className="w-[13%] px-1 py-2.5 text-center text-[10px] font-bold uppercase tracking-wide text-muted sm:px-2">
                          Receipt
                        </th>
                      </tr>
                    </thead>

                    <tbody className="divide-y divide-border">
                      {dashboard.payments.map((payment) => (
                        <tr
                          key={payment.id}
                          className="transition-colors hover:bg-primary/[0.035]"
                        >
                          <td className="break-words px-2 py-3 sm:px-3">
                            <span className="text-[11px] font-semibold leading-4 text-text sm:text-xs">
                              {payment.invoiceNumber}
                            </span>
                          </td>

                          <td className="break-words px-1.5 py-3 sm:px-2">
                            <span className="text-[10px] font-medium leading-4 text-text sm:text-xs">
                              {formatDate(payment.paymentDate)}
                            </span>
                          </td>

                          <td className="break-words px-1.5 py-3 sm:px-2">
                            <span className="text-[10px] font-semibold leading-4 text-text sm:text-xs">
                              {readableStatus(payment.paymentMethod)}
                            </span>
                          </td>

                          <td className="break-words px-1.5 py-3 sm:px-2">
                            <span className={`inline-flex max-w-full rounded-md border px-1.5 py-1 text-[9px] font-bold leading-3 sm:px-2 sm:text-[10px] ${paymentStatusColor(payment.status)}`}>
                              {readableStatus(payment.status)}
                            </span>
                          </td>

                          <td className="break-words px-1.5 py-3 text-right sm:px-2">
                            <span className="text-[10px] font-bold leading-4 tabular-nums text-text sm:text-xs">
                              {money(payment.amount, payment.currency ?? currency)}
                            </span>
                          </td>

                          <td className="px-1 py-3 text-center sm:px-2">
                            {['COMPLETED', 'PARTIAL'].includes(payment.status) && (
                              <Button
                                variant="secondary"
                                className="h-7 rounded-md border-border px-1.5 text-[9px] sm:px-2 sm:text-[10px]"
                                isLoading={loadingReceipt === payment.id}
                                onClick={() => void downloadReceipt(payment.id)}
                              >
                                PDF
                              </Button>
                            )}

                            {!['COMPLETED', 'PARTIAL'].includes(payment.status) && (
                              <span className="text-[10px] text-muted">—</span>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                ) : (
                  <div className="p-6">
                    <EmptyState
                      title="No payments recorded"
                      description="Your payment transactions will appear here."
                    />
                  </div>
                )}
              </div>
            </section>

            <ClientBankSlips invoices={dashboard.invoices} />
          </div>

          <aside className="min-w-0 xl:sticky xl:top-5 xl:self-start">
            <div className="flex flex-col overflow-hidden rounded-2xl border border-primary/20 bg-surface shadow-md xl:h-[calc(100vh-2.5rem)] xl:min-h-[500px]">
              <div className="relative shrink-0 overflow-hidden border-b border-primary/10 bg-gradient-to-br from-primary/[0.12] via-background to-surface p-4">
                <div className="relative z-10">
                  <Badge status="success" label="ACCOUNT SUPPORT" />

                  <h2 className="mt-2 text-lg font-bold tracking-tight text-text">
                    Need some help?
                  </h2>

                  <p className="mt-1 text-xs leading-5 text-muted">
                    Ask our AI assistant about your invoices, payments
                    or outstanding balance.
                  </p>
                </div>

                <div className="pointer-events-none absolute -right-8 -top-8 h-28 w-28 rounded-full bg-primary/[0.08]" />
              </div>

              <div className="min-h-0 flex-1 overflow-y-auto p-4">
                <AiQueryAssistant />
              </div>
            </div>
          </aside>
        </div>
      )}

      <Dialog
        open={checkout !== null}
        onOpenChange={(open) => {
          if (!open) setCheckout(null)
        }}
        title="Demo checkout"
        description="This preview shows the checkout details. Your balance changes only after a confirmed payment."
      >
        {checkout && (
          <div className="space-y-4">
            <Callout title={`${checkout.provider} demo`}>
              Amount: {money(checkout.amount, checkout.currency ?? currency)}.
              Reference: {checkout.gatewayReference}.
            </Callout>

            {checkout.checkoutUrl && (
              <a
                className="block break-all rounded-xl border border-border bg-background p-4 text-sm font-medium text-link underline"
                href={checkout.checkoutUrl}
                target="_blank"
                rel="noreferrer"
              >
                Open checkout URL
              </a>
            )}

            <Button
              variant="secondary"
              onClick={() => setCheckout(null)}
            >
              Close
            </Button>
          </div>
        )}
      </Dialog>
    </div>
  )
}
