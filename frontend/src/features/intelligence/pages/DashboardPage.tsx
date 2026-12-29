/**
 * Dashboard Page component/module.
 * This module has no dedicated props contract.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useEffect, useState } from 'react'
import { Badge, Callout, DataTable, EmptyState, Feedback, MetricCard, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../../billing/utils'
import type { DashboardSummary } from '../types'

function TrendChart({ data }: { data: DashboardSummary['monthlyTrends'] }) {
  const maximum = Math.max(1, ...data.flatMap((item) => [item.revenue, item.expense]))
  const chartHeight = 150
  const groupWidth = 540 / Math.max(data.length, 1)

  return (
    <div className="overflow-x-auto">
      <svg className="min-w-[560px] w-full" viewBox="0 0 600 210" role="img"
        aria-label="Monthly revenue and expense comparison">
        <line x1="30" y1={chartHeight + 8} x2="590" y2={chartHeight + 8} stroke="#DCE3ED" />
        {data.map((item, index) => {
          const x = 36 + index * groupWidth
          const revenueHeight = (item.revenue / maximum) * chartHeight
          const expenseHeight = (item.expense / maximum) * chartHeight
          return (
            <g key={item.month}>
              <rect x={x} y={chartHeight + 8 - revenueHeight} width="22" height={revenueHeight}
                rx="3" fill="#142B4D" />
              <rect x={x + 26} y={chartHeight + 8 - expenseHeight} width="22" height={expenseHeight}
                rx="3" fill="#DCE3ED" />
              <text x={x + 24} y="183" textAnchor="middle" fill="#142B4D" fontSize="10">
                {item.month.slice(5)}
              </text>
            </g>
          )
        })}
      </svg>
      <div className="mt-1 flex gap-5 text-xs text-muted">
        <span className="flex items-center gap-2"><i className="h-2.5 w-2.5 rounded-sm bg-primary" />Revenue</span>
        <span className="flex items-center gap-2"><i className="h-2.5 w-2.5 rounded-sm bg-[#DCE3ED]" />Expenses</span>
      </div>
    </div>
  )
}

function invoiceBadge(status: string): 'success' | 'warning' | 'error' | 'neutral' {
  if (status === 'PAID') return 'success'
  if (status === 'OVERDUE') return 'error'
  if (status === 'PARTIALLY_PAID') return 'warning'
  return 'neutral'
}

export function DashboardPage() {
  const { user } = useAuth()
  const currency = user?.currency ?? 'USD'
  const [summary, setSummary] = useState<DashboardSummary | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    const refresh = () => {
      void api.get<DashboardSummary>('/dashboard/summary')
        .then(({ data }) => setSummary(data))
        .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
    }
    refresh()
    const interval = window.setInterval(refresh, 15000)
    window.addEventListener('focus', refresh)
    return () => {
      window.clearInterval(interval)
      window.removeEventListener('focus', refresh)
    }
  }, [])

  return (
    <div className="space-y-6">
      <SectionHeading title="Financial dashboard" subtitle={`Cash receipts, paid expenses, and receivables in ${currency}.`} />
      {error && <Feedback type="error" message={error} />}
      {!summary && !error && <p className="text-sm text-muted">Loading financial summary...</p>}
      {summary && (
        <>
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <MetricCard label="Net cash receipts" value={money(summary.totalRevenue, currency)} />
            <MetricCard label="Outstanding invoices" value={money(summary.outstandingBalance, currency)} />
            <MetricCard label="Expenses paid this month" value={money(summary.monthlyExpenses, currency)} />
            <MetricCard label="90-day forecast growth" value={`${summary.projected90DayGrowth.toFixed(1)}%`}
              context="Projected net cash flow compared with the previous 90 days" />
          </div>

          <section className="space-y-4 rounded-card border border-border bg-surface p-5">
            <h2 className="font-semibold text-text">Net receipts and paid expenses</h2>
            <TrendChart data={summary.monthlyTrends} />
          </section>

          <section className="space-y-3">
            <h2 className="font-semibold text-text">AI financial insights</h2>
            {summary.aiInsights.length
              ? summary.aiInsights.map((insight, index) => (
                <Callout key={`${index}-${insight}`} title="Business insight">{insight}</Callout>
              ))
              : <EmptyState title="No insights yet" description="Insights will appear when financial activity is available." />}
          </section>

          <section className="space-y-3">
            <h2 className="font-semibold text-text">Recent invoices</h2>
            {summary.recentInvoices.length
              ? <DataTable headers={['Invoice', 'Client', 'Issue date', 'Due date', 'Status', 'Balance']}>
                {summary.recentInvoices.map((invoice) => (
                  <tr key={invoice.id}>
                    <td className="px-4 py-3 font-medium">{invoice.invoiceNumber}</td>
                    <td className="px-4 py-3">{invoice.clientName}</td>
                    <td className="px-4 py-3">{invoice.issueDate}</td>
                    <td className="px-4 py-3">{invoice.dueDate}</td>
                    <td className="px-4 py-3"><Badge status={invoiceBadge(invoice.status)} label={invoice.status} /></td>
                    <td className="px-4 py-3">{money(invoice.amountDue, currency)}</td>
                  </tr>
                ))}
              </DataTable>
              : <EmptyState title="No invoices available" description="Recent invoices will appear here when created." />}
          </section>
        </>
      )}
    </div>
  )
}
