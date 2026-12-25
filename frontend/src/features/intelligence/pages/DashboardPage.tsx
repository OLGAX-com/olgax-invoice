
import { useEffect, useState } from 'react'
import {
  EmptyState,
  Feedback,
  MetricCard,
  SectionHeading,
} from '../../../components/ui'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../../billing/utils'
import type { DashboardSummary } from '../types'
import { useAuth } from '../../../context/useAuth'

function TrendChart({ data }: { data: DashboardSummary['monthlyTrends'] }) {
  const chartWidth = 540
  const chartHeight = 150
  const chartTop = 15
  const chartBottom = chartTop + chartHeight
  const values = data.flatMap((item) => [item.revenue, item.expense])
  const maximum = Math.max(1, ...values) * 1.15
  const step = chartWidth / Math.max(data.length - 1, 1)

  const getX = (index: number) =>
    data.length === 1 ? chartWidth / 2 + 30 : 30 + index * step

  const getY = (value: number) =>
    chartBottom - (value / maximum) * chartHeight

  const revenuePoints = data
    .map((item, index) => `${getX(index)},${getY(item.revenue)}`)
    .join(' ')

  const expensePoints = data
    .map((item, index) => `${getX(index)},${getY(item.expense)}`)
    .join(' ')

  if (!data.length) {
    return (
      <p className="text-sm text-muted">
        No monthly financial data available yet.
      </p>
    )
  }

  return (
    <div className="w-full min-w-0">
      <svg
        className="block w-full"
        viewBox="0 0 600 215"
        role="img"
        aria-label="Monthly revenue and expense line chart"
      >
        <defs>
          <linearGradient id="revenueFill" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#172B4D" stopOpacity="0.18" />
            <stop offset="100%" stopColor="#172B4D" stopOpacity="0" />
          </linearGradient>
        </defs>

        {[0, 0.25, 0.5, 0.75, 1].map((level) => {
          const y = chartBottom - level * chartHeight

          return (
            <line
              key={level}
              x1="30"
              y1={y}
              x2="570"
              y2={y}
              stroke="#E2E8F0"
              strokeDasharray="4 5"
            />
          )
        })}

        {data.length > 1 && (
          <polygon
            points={`30,${chartBottom} ${revenuePoints} 570,${chartBottom}`}
            fill="url(#revenueFill)"
          />
        )}

        <polyline
          points={revenuePoints}
          fill="none"
          stroke="#172B4D"
          strokeWidth="3.5"
          strokeLinecap="round"
          strokeLinejoin="round"
        />

        <polyline
          points={expensePoints}
          fill="none"
          stroke="#94A3B8"
          strokeWidth="3"
          strokeLinecap="round"
          strokeLinejoin="round"
        />

        {data.map((item, index) => (
          <g key={item.month}>
            <circle
              cx={getX(index)}
              cy={getY(item.revenue)}
              r="4.5"
              fill="#172B4D"
              stroke="#FFFFFF"
              strokeWidth="2"
            >
              <title>Revenue: {item.revenue}</title>
            </circle>

            <circle
              cx={getX(index)}
              cy={getY(item.expense)}
              r="4.5"
              fill="#94A3B8"
              stroke="#FFFFFF"
              strokeWidth="2"
            >
              <title>Expenses: {item.expense}</title>
            </circle>

            <text
              x={getX(index)}
              y="188"
              textAnchor="middle"
              fill="#64748B"
              fontSize="10"
            >
              {item.month.slice(5)}
            </text>
          </g>
        ))}
      </svg>

      <div className="mt-3 flex gap-6 text-xs text-muted">
        <span className="flex items-center gap-2">
          <i className="h-2.5 w-2.5 rounded-full bg-[#172B4D]" />
          Revenue
        </span>

        <span className="flex items-center gap-2">
          <i className="h-2.5 w-2.5 rounded-full bg-[#94A3B8]" />
          Expenses
        </span>
      </div>
    </div>
  )
}

function invoiceStatusStyle(status: string) {
  switch (status) {
    case 'PAID':
      return {
        label: 'PAID',
        mobileLabel: 'PAID',
        pill: 'bg-emerald-50 text-emerald-700 border-emerald-200',
        dot: 'bg-emerald-500',
      }

    case 'OVERDUE':
      return {
        label: 'OVERDUE',
        mobileLabel: 'OVERDUE',
        pill: 'bg-rose-50 text-rose-700 border-rose-200',
        dot: 'bg-rose-500',
      }

    case 'PARTIALLY_PAID':
      return {
        label: 'PARTIALLY PAID',
        mobileLabel: 'PARTIAL',
        pill: 'bg-amber-50 text-amber-700 border-amber-200',
        dot: 'bg-amber-500',
      }

    case 'PENDING':
      return {
        label: 'PENDING',
        mobileLabel: 'PENDING',
        pill: 'bg-blue-50 text-blue-700 border-blue-200',
        dot: 'bg-blue-500',
      }

    default:
      return {
        label: status.replace(/_/g, ' '),
        mobileLabel: status.replace(/_/g, ' '),
        pill: 'bg-slate-100 text-slate-700 border-slate-200',
        dot: 'bg-slate-500',
      }
  }
}

export function DashboardPage() {
  const { user } = useAuth()
  const currency = user?.currency ?? 'USD'

  const [summary, setSummary] = useState<DashboardSummary | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    api
      .get<DashboardSummary>('/dashboard/summary')
      .then(({ data }) => setSummary(data))
      .catch((requestError: unknown) =>
        setError(billingErrorMessage(requestError))
      )
  }, [])

  return (
    <div className="space-y-6">
      <SectionHeading
        title="Financial dashboard"
        subtitle="A tenant-scoped view of revenue, receivables, and cash flow."
      />

      {error && <Feedback type="error" message={error} />}

      {!summary && !error && (
        <p className="text-sm text-muted">Loading financial summary...</p>
      )}

      {summary && (
        <>
          <section className="space-y-3">
            <h2 className="font-semibold text-text">Financial overview</h2>

            <div className="grid gap-4 sm:grid-cols-2 2xl:grid-cols-4">
              <MetricCard
                label="Total revenue"
                value={money(summary.totalRevenue, currency)}
                context="Net cash receipts"
                className="min-h-[124px] rounded-t-2xl rounded-b-md border-t-4 border-t-[#172B4D] bg-white p-5 shadow-[0_6px_20px_rgba(37,99,235,0.30)] transition-all duration-300 hover:-translate-y-1 hover:shadow-[0_3px_12px_rgba(37,99,235,0.14)]"
              />

              <MetricCard
                label="Outstanding invoices"
                value={money(summary.outstandingBalance, currency)}
                context="Remaining amount to collect"
                className="min-h-[124px] rounded-t-2xl rounded-b-md border-t-4 border-t-[#172B4D] bg-white p-5 shadow-[0_6px_20px_rgba(37,99,235,0.30)] transition-all duration-300 hover:-translate-y-1 hover:shadow-[0_3px_12px_rgba(37,99,235,0.14)]"
              />

              <MetricCard
                label="Overdue amount"
                value={money(summary.overdueAmount, currency)}
                context="Remaining balance on overdue invoices"
                className="min-h-[124px] rounded-t-2xl rounded-b-md border-t-4 border-t-[#172B4D] bg-white p-5 shadow-[0_6px_20px_rgba(37,99,235,0.30)] transition-all duration-300 hover:-translate-y-1 hover:shadow-[0_3px_12px_rgba(37,99,235,0.14)]"
              />

              <MetricCard
                label="Net profit"
                value={money(summary.netProfit, currency)}
                context="Current month revenue minus expenses"
                className="min-h-[124px] rounded-t-2xl rounded-b-md border-t-4 border-t-[#172B4D] bg-white p-5 shadow-[0_6px_20px_rgba(37,99,235,0.30)] transition-all duration-300 hover:-translate-y-1 hover:shadow-[0_3px_12px_rgba(37,99,235,0.14)]"
              />
            </div>
          </section>

          <section className="grid grid-cols-1 gap-4 2xl:grid-cols-2">
            <div className="space-y-4 rounded-xl border border-slate-200 bg-white p-5 shadow-[0_5px_18px_rgba(37,99,235,0.24)] transition-all duration-300 hover:shadow-[0_3px_12px_rgba(37,99,235,0.12)]">
              <h2 className="font-semibold text-text">
                Revenue vs expenses
              </h2>

              <TrendChart data={summary.monthlyTrends} />
            </div>

            <div className="space-y-3 rounded-xl border border-slate-200 bg-white p-5 shadow-[0_5px_18px_rgba(37,99,235,0.24)] transition-all duration-300 hover:shadow-[0_3px_12px_rgba(37,99,235,0.12)]">
              <h2 className="font-semibold text-text">
                AI financial insights
              </h2>

              {summary.aiInsights.length ? (
                <div className="space-y-3">
                  {summary.aiInsights.map((insight, index) => {
                    const text = insight.toLowerCase()

                    const isAnomaly = text.includes('unusually')
                    const isCashRisk = text.includes('cash outflow may exceed')
                    const isCashFlow = text.includes('projected net cash flow')
                    const isReceivable = text.includes('outstanding receivables')
                    const isInsufficient = text.includes('not enough')

                    const title = isAnomaly
                      ? 'Unusual financial activity'
                      : isCashRisk
                        ? 'Cash-flow risk'
                        : isCashFlow
                          ? '90-day cash-flow outlook'
                          : isReceivable
                            ? 'Outstanding receivables'
                            : isInsufficient
                              ? 'Financial data availability'
                              : 'Business insight'

                    return (
                      <div
                        key={`${index}-${insight}`}
                        className="rounded-lg border-y border-r border-slate-200 border-l-4 border-l-[#172B4D] bg-slate-50 p-4 shadow-[0_4px_15px_rgba(37,99,235,0.26)] transition-all duration-300 hover:-translate-y-0.5 hover:shadow-[0_3px_10px_rgba(37,99,235,0.12)]"
                      >
                        <p className="mb-1 text-sm font-semibold text-text">
                          {title}
                        </p>

                        <p className="text-sm leading-6 text-muted">
                          {insight}
                        </p>
                      </div>
                    )
                  })}
                </div>
              ) : (
                <EmptyState
                  title="No insights yet"
                  description="Insights will appear when financial activity is available."
                />
              )}
            </div>
          </section>

          <section className="dashboard-invoices-section space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h2 className="font-semibold text-text">Recent invoices</h2>
                <p className="mt-1 text-xs text-muted">
                  Latest invoice activity and payment status
                </p>
              </div>

              <span className="rounded-full border border-border bg-surface px-3 py-1 text-xs font-medium text-muted">
                {summary.recentInvoices.length} invoices
              </span>
            </div>

            {summary.recentInvoices.length ? (
              <div className="w-full min-w-0 overflow-hidden rounded-xl border border-border bg-surface shadow-sm">
                <table className="w-full table-fixed border-collapse">
                  <colgroup>
                    <col className="w-[17%] sm:w-[16%]" />
                    <col className="w-[19%] sm:w-[20%]" />
                    <col className="w-[14%] sm:w-[14%]" />
                    <col className="w-[14%] sm:w-[14%]" />
                    <col className="w-[17%] sm:w-[18%]" />
                    <col className="w-[19%] sm:w-[18%]" />
                  </colgroup>

                  <thead>
                    <tr className="bg-[#172B4D] text-white">
                      <th className="px-2 py-3 text-left text-[9px] font-semibold uppercase tracking-wide sm:px-4 sm:text-[11px]">
                        Invoice
                      </th>
                      <th className="px-2 py-3 text-left text-[9px] font-semibold uppercase tracking-wide sm:px-4 sm:text-[11px]">
                        Client
                      </th>
                      <th className="px-1 py-3 text-center text-[9px] font-semibold uppercase tracking-wide sm:px-3 sm:text-[11px]">
                        <span className="hidden sm:inline">Issue date</span>
                        <span className="sm:hidden">Issued</span>
                      </th>
                      <th className="px-1 py-3 text-center text-[9px] font-semibold uppercase tracking-wide sm:px-3 sm:text-[11px]">
                        <span className="hidden sm:inline">Due date</span>
                        <span className="sm:hidden">Due</span>
                      </th>
                      <th className="px-1 py-3 text-center text-[9px] font-semibold uppercase tracking-wide sm:px-3 sm:text-[11px]">
                        Status
                      </th>
                      <th className="px-2 py-3 text-right text-[9px] font-semibold uppercase tracking-wide sm:px-4 sm:text-[11px]">
                        Balance
                      </th>
                    </tr>
                  </thead>

                  <tbody className="divide-y divide-border">
                    {summary.recentInvoices.map((invoice, index) => {
                      const status = invoiceStatusStyle(invoice.status)

                      return (
                        <tr
                          key={invoice.id}
                          className={`transition-colors hover:bg-activeSurface ${
                            index % 2 === 1 ? 'bg-canvas/40' : 'bg-surface'
                          }`}
                        >
                          <td className="px-2 py-3 text-left align-middle sm:px-4 sm:py-4">
                            <span className="block break-words text-[9px] font-bold leading-4 text-primary sm:text-xs">
                              {invoice.invoiceNumber}
                            </span>
                          </td>

                          <td className="px-2 py-3 text-left align-middle sm:px-4 sm:py-4">
                            <span className="block break-words text-[9px] font-medium leading-4 text-text sm:text-xs">
                              {invoice.clientName}
                            </span>
                          </td>

                          <td className="px-1 py-3 text-center align-middle sm:px-3 sm:py-4">
                            <span className="block break-words text-[9px] leading-4 text-muted sm:text-xs">
                              {invoice.issueDate}
                            </span>
                          </td>

                          <td className="px-1 py-3 text-center align-middle sm:px-3 sm:py-4">
                            <span className="block break-words text-[9px] leading-4 text-muted sm:text-xs">
                              {invoice.dueDate}
                            </span>
                          </td>

                          <td className="px-1 py-3 text-center align-middle sm:px-3 sm:py-4">
                            <span
                              className={`inline-flex max-w-full items-center justify-center gap-1 rounded-full border px-1.5 py-1 text-[8px] font-bold leading-tight sm:gap-1.5 sm:px-2.5 sm:text-[10px] ${status.pill}`}
                            >
                              <span
                                className={`h-1.5 w-1.5 shrink-0 rounded-full sm:h-2 sm:w-2 ${status.dot}`}
                              />
                              <span className="break-words">
                                <span className="sm:hidden">
                                  {status.mobileLabel}
                                </span>
                                <span className="hidden sm:inline">
                                  {status.label}
                                </span>
                              </span>
                            </span>
                          </td>

                          <td className="px-2 py-3 text-right align-middle sm:px-4 sm:py-4">
                            <span className="block break-words text-[9px] font-bold leading-4 text-text sm:text-xs">
                              {money(invoice.amountDue, currency)}
                            </span>
                          </td>
                        </tr>
                      )
                    })}
                  </tbody>
                </table>
              </div>
            ) : (
              <EmptyState
                title="No invoices available"
                description="Recent invoices will appear here when created."
              />
            )}
          </section>
        </>
      )}
    </div>
  )
}
