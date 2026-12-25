
import { useEffect, useMemo, useState } from 'react'
import {
  Badge,
  Button,
  EmptyState,
  Feedback,
  SectionHeading,
} from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../../billing/utils'
import type { CashFlowForecast, CashFlowProjection } from '../types'

type ForecastPeriod = 30 | 60 | 90

function formatDate(value: string) {
  return new Date(`${value}T00:00:00`).toLocaleDateString(undefined, {
    month: 'short',
    day: 'numeric',
  })
}

function escapeCsv(value: string | number) {
  return `"${String(value).replace(/"/g, '""')}"`
}

function escapeHtml(value: string | number) {
  return String(value).replace(/[&<>"']/g, (char) => ({
    '&': '&amp;',
    '<': '&lt;',
    '>': '&gt;',
    '"': '&quot;',
    "'": '&#39;',
  })[char]!)
}

function createLinePath(points: { x: number; y: number }[]) {
  if (!points.length) return ''

  return points.map((point, index) =>
    `${index === 0 ? 'M' : 'L'} ${point.x} ${point.y}`,
  ).join(' ')
}

function compactCurrency(value: number, currency: string) {
  return new Intl.NumberFormat(undefined, {
    style: 'currency',
    currency,
    notation: 'compact',
    maximumFractionDigits: 1,
  }).format(value)
}

export function InsightsForecastPage() {
  const { user } = useAuth()
  const currency = user?.currency ?? 'USD'

  const [forecast, setForecast] = useState<CashFlowForecast | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const [period, setPeriod] = useState<ForecastPeriod>(90)
  const [exporting, setExporting] = useState(false)

  useEffect(() => {
    let active = true

    api.get<CashFlowForecast>('/intelligence/forecast')
      .then(({ data }) => {
        if (active) setForecast(data)
      })
      .catch((requestError: unknown) => {
        if (active) setError(billingErrorMessage(requestError))
      })

    return () => {
      active = false
    }
  }, [])

  const refresh = async () => {
    setError('')
    setLoading(true)

    try {
      const { data } = await api.post<CashFlowForecast>(
        '/intelligence/forecast/refresh',
      )
      setForecast(data)
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }

  const projections = useMemo(() => {
    if (!forecast) return []

    const today = new Date()
    today.setHours(0, 0, 0, 0)

    const limit = new Date(today)
    limit.setDate(limit.getDate() + period)

    return forecast.projections.filter((item) => {
      const target = new Date(`${item.targetDate}T00:00:00`)
      return target >= today && target <= limit
    })
  }, [forecast, period])

  const totals = useMemo(
    () => projections.reduce(
      (result, item) => ({
        inflow: result.inflow + item.projectedInflow,
        outflow: result.outflow + item.projectedOutflow,
      }),
      { inflow: 0, outflow: 0 },
    ),
    [projections],
  )

  const net = totals.inflow - totals.outflow

  const chart = useMemo(() => {
    if (!projections.length) return null

    const width = 760
    const height = 360
    const left = 75
    const right = 25
    const top = 30
    const bottom = 60
    const chartWidth = width - left - right
    const chartHeight = height - top - bottom

    const values = projections.flatMap((item) => [
      item.projectedInflow,
      item.projectedOutflow,
      item.projectedInflow - item.projectedOutflow,
    ])

    const maximum = Math.max(1, ...values)
    const minimum = Math.min(0, ...values)
    const range = Math.max(1, maximum - minimum)

    const xFor = (index: number) =>
      projections.length === 1
        ? left + chartWidth / 2
        : left + (index / (projections.length - 1)) * chartWidth

    const yFor = (value: number) =>
      top + ((maximum - value) / range) * chartHeight

    const inflow = projections.map((item, index) => ({
      x: xFor(index),
      y: yFor(item.projectedInflow),
    }))

    const outflow = projections.map((item, index) => ({
      x: xFor(index),
      y: yFor(item.projectedOutflow),
    }))

    const netFlow = projections.map((item, index) => ({
      x: xFor(index),
      y: yFor(item.projectedInflow - item.projectedOutflow),
    }))

    const labelStep = Math.max(1, Math.ceil(projections.length / 6))

    return {
      width,
      height,
      left,
      right,
      top,
      bottom,
      chartWidth,
      chartHeight,
      maximum,
      minimum,
      zeroY: yFor(0),
      inflow,
      outflow,
      netFlow,
      labels: projections
        .map((item, index) => ({
          x: xFor(index),
          label: formatDate(item.targetDate),
          index,
        }))
        .filter((item) =>
          item.index % labelStep === 0 ||
          item.index === projections.length - 1
        ),
    }
  }, [projections])

  const exportCsv = () => {
    if (!projections.length) return

    setExporting(true)

    try {
      const rows = [
        [
          'Target date',
          'Projected inflow',
          'Projected outflow',
          'Net projection',
          'Confidence lower',
          'Confidence upper',
        ],
        ...projections.map((item) => [
          item.targetDate,
          item.projectedInflow,
          item.projectedOutflow,
          item.projectedInflow - item.projectedOutflow,
          item.confidenceLower,
          item.confidenceUpper,
        ]),
      ]

      const csv = rows
        .map((row) => row.map(escapeCsv).join(','))
        .join('\n')

      const blob = new Blob([csv], {
        type: 'text/csv;charset=utf-8;',
      })

      const url = URL.createObjectURL(blob)
      const link = document.createElement('a')

      link.href = url
      link.download = `cash-flow-forecast-${period}-days.csv`
      link.click()

      window.setTimeout(() => URL.revokeObjectURL(url), 1000)
    } finally {
      setExporting(false)
    }
  }

  const exportPdf = () => {
    if (!forecast || !projections.length) return

    const chartElement = document.querySelector(
      '.forecast-chart svg',
    )

    const chartHtml = chartElement?.outerHTML ?? ''

    const reportWindow = window.open(
      '',
      '_blank',
      'width=1200,height=850',
    )

    if (!reportWindow) {
      setError('Please allow pop-ups to export the PDF report.')
      return
    }

    const generatedDate = new Date().toLocaleString()

    const tableRows = projections.map((item) => {
      const rowNet = item.projectedInflow - item.projectedOutflow

      return `
        <tr>
          <td>${escapeHtml(formatDate(item.targetDate))}</td>
          <td class="inflow">${escapeHtml(money(item.projectedInflow, currency))}</td>
          <td class="outflow">${escapeHtml(money(item.projectedOutflow, currency))}</td>
          <td class="${rowNet < 0 ? 'negative' : 'net'}">
            ${escapeHtml(money(rowNet, currency))}
          </td>
          <td>
            ${escapeHtml(money(item.confidenceLower, currency))}
            – ${escapeHtml(money(item.confidenceUpper, currency))}
          </td>
        </tr>
      `
    }).join('')

    const anomalyHtml = forecast.anomalies.length
      ? forecast.anomalies.map((item) => `
          <div class="alert">
            <span class="alert-icon">!</span>
            <p>${escapeHtml(item)}</p>
          </div>
        `).join('')
      : '<div class="no-alerts">No unusual financial patterns detected.</div>'

    reportWindow.document.open()

    reportWindow.document.write(`
      <!DOCTYPE html>
      <html>
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>Cash Flow Forecast Report</title>

          <style>
            @page {
              size: A4 landscape;
              margin: 12mm;
            }

            * {
              box-sizing: border-box;
            }

            html,
            body {
              margin: 0;
              padding: 0;
              background: #ffffff;
              color: #172B4D;
              font-family: Arial, Helvetica, sans-serif;
              font-size: 11px;
              -webkit-print-color-adjust: exact;
              print-color-adjust: exact;
            }

            body {
              padding: 20px;
            }

            .report {
              width: 100%;
              max-width: 1100px;
              margin: 0 auto;
            }

            .header {
              display: flex;
              justify-content: space-between;
              align-items: flex-start;
              border-bottom: 3px solid #172B4D;
              padding-bottom: 14px;
              margin-bottom: 18px;
            }

            h1 {
              font-size: 25px;
              margin: 0 0 6px;
              color: #172B4D;
            }

            .subtitle {
              color: #64748B;
              font-size: 11px;
              line-height: 1.6;
            }

            .meta {
              text-align: right;
              color: #64748B;
              line-height: 1.8;
              font-size: 10px;
            }

            .section-title {
              font-size: 15px;
              font-weight: 700;
              margin: 18px 0 10px;
              color: #172B4D;
            }

            .metrics {
              display: grid;
              grid-template-columns: repeat(4, minmax(0, 1fr));
              gap: 12px;
              margin-bottom: 18px;
            }

            .metric {
              border: 1px solid #DCE5F0;
              border-top: 4px solid #2563EB;
              border-radius: 8px;
              padding: 13px;
              background: #ffffff;
              min-width: 0;
            }

            .metric:nth-child(2) {
              border-top-color: #D97706;
            }

            .metric:nth-child(3) {
              border-top-color: #172B4D;
            }

            .metric:nth-child(4) {
              border-top-color: #64748B;
            }

            .metric-label {
              color: #64748B;
              font-size: 10px;
              font-weight: 700;
              text-transform: uppercase;
              letter-spacing: .04em;
            }

            .metric-value {
              font-size: 19px;
              font-weight: 700;
              margin-top: 9px;
              overflow-wrap: anywhere;
            }

            .metric-note {
              margin-top: 5px;
              color: #94A3B8;
              font-size: 9px;
            }

            .analysis {
              display: grid;
              grid-template-columns: 1.5fr 1fr;
              gap: 14px;
              align-items: stretch;
            }

            .panel {
              border: 1px solid #DCE5F0;
              border-radius: 8px;
              padding: 13px;
              min-width: 0;
              background: #ffffff;
            }

            .panel h2 {
              font-size: 14px;
              margin: 0 0 10px;
            }

            .chart svg {
              display: block;
              width: 100%;
              height: auto;
              max-height: 220px;
            }

            .alert {
              display: flex;
              align-items: flex-start;
              gap: 9px;
              background: #FFFBF5;
              border: 1px solid #F3D7B0;
              border-radius: 6px;
              padding: 9px;
              margin-bottom: 8px;
              color: #7C4A12;
              line-height: 1.5;
              break-inside: avoid;
            }

            .alert-icon {
              font-weight: bold;
              color: #B45309;
            }

            .alert p {
              margin: 0;
            }

            .no-alerts {
              padding: 14px;
              background: #F8FAFC;
              border: 1px solid #DCE5F0;
              border-radius: 6px;
              color: #475569;
            }

            .details-page {
              page-break-before: always;
              break-before: page;
            }

            .details-page h2 {
              margin-top: 0;
            }

            table {
              width: 100%;
              border-collapse: collapse;
              font-size: 10px;
              table-layout: fixed;
            }

            thead {
              display: table-header-group;
            }

            tr {
              break-inside: avoid;
              page-break-inside: avoid;
            }

            th {
              background: #F1F5F9;
              color: #475569;
              text-align: left;
              text-transform: uppercase;
              font-size: 9px;
              letter-spacing: .04em;
            }

            th,
            td {
              padding: 10px 9px;
              border-bottom: 1px solid #E2E8F0;
              overflow-wrap: anywhere;
            }

            tbody tr:nth-child(even) {
              background: #F8FAFC;
            }

            .inflow {
              color: #2563EB;
              font-weight: 700;
            }

            .outflow {
              color: #B45309;
              font-weight: 700;
            }

            .net {
              color: #172B4D;
              font-weight: 700;
            }

            .negative {
              color: #DC2626;
              font-weight: 700;
            }

            .footer {
              margin-top: 18px;
              padding-top: 9px;
              border-top: 1px solid #E2E8F0;
              color: #94A3B8;
              font-size: 9px;
              text-align: center;
            }

            @media print {
              body {
                padding: 0;
              }

              .report {
                max-width: none;
              }
            }
          </style>
        </head>

        <body>
          <main class="report">
            <header class="header">
              <div>
                <h1>Cash-flow Forecast</h1>
                <div class="subtitle">
                  Financial projection report · ${period}-day forecast
                </div>
              </div>

              <div class="meta">
                <div>Generated: ${escapeHtml(generatedDate)}</div>
                <div>
                  Last calculated:
                  ${escapeHtml(new Date(forecast.forecastRunDate).toLocaleString())}
                </div>
              </div>
            </header>

            <h2 class="section-title">Financial Overview</h2>

            <div class="metrics">
              <div class="metric">
                <div class="metric-label">Projected Inflow</div>
                <div class="metric-value">
                  ${escapeHtml(money(totals.inflow, currency))}
                </div>
                <div class="metric-note">Expected incoming payments</div>
              </div>

              <div class="metric">
                <div class="metric-label">Projected Outflow</div>
                <div class="metric-value">
                  ${escapeHtml(money(totals.outflow, currency))}
                </div>
                <div class="metric-note">Expected expenses and refunds</div>
              </div>

              <div class="metric">
                <div class="metric-label">Net Cash Flow</div>
                <div class="metric-value">
                  ${escapeHtml(money(net, currency))}
                </div>
                <div class="metric-note">Inflow minus outflow</div>
              </div>

              <div class="metric">
                <div class="metric-label">Projection Periods</div>
                <div class="metric-value">${projections.length}</div>
                <div class="metric-note">Weekly projection records</div>
              </div>
            </div>

            <h2 class="section-title">Financial Analysis</h2>

            <div class="analysis">
              <div class="panel chart">
                <h2>Cash-flow Trend</h2>
                ${chartHtml || '<p>Chart data unavailable.</p>'}
              </div>

              <div class="panel">
                <h2>Business Anomaly Alerts</h2>
                ${anomalyHtml}
              </div>
            </div>

            <section class="details-page">
              <h2 class="section-title">Projection Details</h2>

              <p class="subtitle">
                Weekly estimates with statistical confidence ranges.
              </p>

              <table>
                <thead>
                  <tr>
                    <th>Date</th>
                    <th>Projected Inflow</th>
                    <th>Projected Outflow</th>
                    <th>Net Cash Flow</th>
                    <th>Confidence Range</th>
                  </tr>
                </thead>

                <tbody>
                  ${tableRows}
                </tbody>
              </table>

              <div class="footer">
                Cash-flow Forecast Report · ${period}-day projection
              </div>
            </section>
          </main>

          <script>
            window.onload = () => {
              setTimeout(() => {
                window.focus()
                window.print()
              }, 500)
            }
          </script>
        </body>
      </html>
    `)

    reportWindow.document.close()
  }

  return (
    <div className="forecast-page mx-auto max-w-[1440px] space-y-5">
      <SectionHeading
        title="Cash-flow forecast"
        subtitle="Plan ahead with data-driven cash inflow and outflow projections."
        action={
          <Button
            onClick={() => void refresh()}
            isLoading={loading}
            loadingText="Recalculating..."
          >
            Recalculate forecast
          </Button>
        }
      />

      {error && <Feedback type="error" message={error} />}

      {!forecast && !error && (
        <div className="rounded-2xl border border-[#DCE5F0] bg-white p-10 text-center shadow-sm">
          <p className="font-semibold text-[#172B4D]">
            Preparing your forecast
          </p>
          <p className="mt-2 text-sm text-[#64748B]">
            Loading your organization's financial projections...
          </p>
        </div>
      )}

      {forecast && (
        <>
          <section className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-[#DCE5F0] bg-white px-5 py-4 shadow-sm">
            <div>
              <p className="text-xs font-bold uppercase tracking-[0.12em] text-[#64748B]">
                Forecast horizon
              </p>

              <div className="mt-3 inline-flex flex-wrap rounded-xl bg-[#F1F5F9] p-1">
                {([30, 60, 90] as const).map((days) => (
                  <button
                    key={days}
                    type="button"
                    onClick={() => setPeriod(days)}
                    className={`rounded-lg px-5 py-2.5 text-sm font-semibold transition ${
                      period === days
                        ? 'bg-[#172B4D] text-white shadow'
                        : 'text-[#64748B] hover:text-[#172B4D]'
                    }`}
                  >
                    {days} days
                  </button>
                ))}
              </div>
            </div>

            <div className="min-w-[190px] rounded-xl border border-[#E2E8F0] bg-[#F8FAFC] px-4 py-3">
              <p className="text-xs font-medium text-[#64748B]">
                Last calculated
              </p>
              <p className="mt-1 text-sm font-bold text-[#172B4D]">
                {new Date(forecast.forecastRunDate).toLocaleString()}
              </p>
            </div>
          </section>

          <section className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <div className="group rounded-2xl border border-[#DCE5F0] border-t-4 border-t-[#2563EB] bg-white p-5 shadow-sm transition duration-200 hover:-translate-y-1 hover:shadow-md">
              <div className="flex items-center justify-between">
                <p className="text-sm font-semibold text-[#64748B]">Projected inflow</p>
                <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-[#EFF6FF] text-[#2563EB]">
                  <svg viewBox="0 0 24 24" fill="none" className="h-5 w-5" stroke="currentColor" strokeWidth="2">
                    <path d="M12 19V5M6 11l6-6 6 6" strokeLinecap="round" strokeLinejoin="round" />
                  </svg>
                </span>
              </div>
              <p className="mt-4 break-words text-2xl font-bold text-[#172B4D]">
                {money(totals.inflow, currency)}
              </p>
              <p className="mt-2 text-xs text-[#94A3B8]">Expected incoming payments</p>
            </div>

            <div className="group rounded-2xl border border-[#DCE5F0] border-t-4 border-t-[#D97706] bg-white p-5 shadow-sm transition duration-200 hover:-translate-y-1 hover:shadow-md">
              <div className="flex items-center justify-between">
                <p className="text-sm font-semibold text-[#64748B]">Projected outflow</p>
                <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-[#FFF7ED] text-[#D97706]">
                  <svg viewBox="0 0 24 24" fill="none" className="h-5 w-5" stroke="currentColor" strokeWidth="2">
                    <path d="M12 5v14m-6-6 6 6 6-6" strokeLinecap="round" strokeLinejoin="round" />
                  </svg>
                </span>
              </div>
              <p className="mt-4 break-words text-2xl font-bold text-[#172B4D]">
                {money(totals.outflow, currency)}
              </p>
              <p className="mt-2 text-xs text-[#94A3B8]">Expected expenses and refunds</p>
            </div>

            <div className="group rounded-2xl border border-[#DCE5F0] border-t-4 border-t-[#172B4D] bg-white p-5 shadow-sm transition duration-200 hover:-translate-y-1 hover:shadow-md">
              <div className="flex items-center justify-between">
                <p className="text-sm font-semibold text-[#64748B]">Net cash flow</p>
                <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-[#F1F5F9] text-[#172B4D]">
                  <svg viewBox="0 0 24 24" fill="none" className="h-5 w-5" stroke="currentColor" strokeWidth="2">
                    <path d="M4 17l6-6 4 4 6-8" strokeLinecap="round" strokeLinejoin="round" />
                    <path d="M14 7h6v6" strokeLinecap="round" strokeLinejoin="round" />
                  </svg>
                </span>
              </div>
              <p className={`mt-4 break-words text-2xl font-bold ${
                net < 0 ? 'text-[#DC2626]' : 'text-[#172B4D]'
              }`}>
                {money(net, currency)}
              </p>
              <p className="mt-2 text-xs text-[#94A3B8]">Inflow minus outflow</p>
            </div>

            <div className="group rounded-2xl border border-[#DCE5F0] border-t-4 border-t-[#64748B] bg-white p-5 shadow-sm transition duration-200 hover:-translate-y-1 hover:shadow-md">
              <div className="flex items-center justify-between">
                <p className="text-sm font-semibold text-[#64748B]">Projection periods</p>
                <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-[#F1F5F9] text-[#64748B]">
                  <svg viewBox="0 0 24 24" fill="none" className="h-5 w-5" stroke="currentColor" strokeWidth="2">
                    <rect x="3" y="4" width="18" height="17" rx="2" />
                    <path d="M16 2v4M8 2v4M3 10h18" strokeLinecap="round" />
                  </svg>
                </span>
              </div>
              <p className="mt-4 text-2xl font-bold text-[#172B4D]">
                {projections.length}
              </p>
              <p className="mt-2 text-xs text-[#94A3B8]">Weekly projection records</p>
            </div>
          </section>

          <section className="mx-auto grid w-full max-w-6xl items-stretch gap-4 xl:grid-cols-2">
            <div className="flex min-w-0 flex-col overflow-hidden rounded-2xl border border-[#DCE5F0] bg-white shadow-sm">
              <div className="border-b border-[#E8EEF5] px-5 py-4">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <h2 className="text-lg font-bold text-[#172B4D]">
                      Cash-flow trend
                    </h2>
                    <p className="mt-1 text-sm text-[#64748B]">
                      Weekly comparison of expected inflows, outflows and net flow.
                    </p>
                  </div>
                  <span className="rounded-lg bg-[#F1F5F9] px-3 py-1.5 text-xs font-semibold text-[#475569]">
                    {period}-day view
                  </span>
                </div>

                <div className="mt-4 flex flex-wrap gap-x-5 gap-y-2 text-xs font-semibold text-[#475569]">
                  <span className="flex items-center gap-2">
                    <span className="h-2.5 w-2.5 rounded-full bg-[#2563EB]" />
                    Inflow
                  </span>
                  <span className="flex items-center gap-2">
                    <span className="h-2.5 w-2.5 rounded-full bg-[#D97706]" />
                    Outflow
                  </span>
                  <span className="flex items-center gap-2">
                    <span className="h-2.5 w-2.5 rounded-full bg-[#0F766E]" />
                    Net cash flow
                  </span>
                </div>
              </div>

              {chart ? (
                <div className="forecast-chart flex flex-1 items-center justify-center bg-gradient-to-b from-white to-[#FAFCFF] px-3 py-5 sm:px-4">
                  <svg
                    viewBox={`0 0 ${chart.width} ${chart.height}`}
                    role="img"
                    aria-label="Cash-flow trend line chart"
                    className="mx-auto block h-auto w-full max-w-[680px]"
                  >
                    <defs>
                      <linearGradient id="inflow-area" x1="0" y1="0" x2="0" y2="1">
                        <stop offset="0%" stopColor="#2563EB" stopOpacity="0.14" />
                        <stop offset="100%" stopColor="#2563EB" stopOpacity="0" />
                      </linearGradient>
                    </defs>

                    <path
                      d={`${createLinePath(chart.inflow)} L ${chart.inflow[chart.inflow.length - 1].x} ${chart.zeroY} L ${chart.inflow[0].x} ${chart.zeroY} Z`}
                      fill="url(#inflow-area)"
                    />

                    {[0, 1, 2, 3].map((line) => {
                      const value =
                        chart.maximum - (chart.maximum - chart.minimum) * line / 3
                      const y = chart.top + chart.chartHeight * line / 3

                      return (
                        <g key={line}>
                          <line
                            x1={chart.left}
                            y1={y}
                            x2={chart.width - chart.right}
                            y2={y}
                            stroke="#E8EEF5"
                            strokeDasharray="4 5"
                          />
                          <text
                            x={chart.left - 10}
                            y={y + 4}
                            textAnchor="end"
                            fontSize="10"
                            fill="#64748B"
                          >
                            {compactCurrency(value, currency)}
                          </text>
                        </g>
                      )
                    })}

                    <line
                      x1={chart.left}
                      y1={chart.zeroY}
                      x2={chart.width - chart.right}
                      y2={chart.zeroY}
                      stroke="#CBD5E1"
                      strokeWidth="1.5"
                    />

                    <path
                      d={createLinePath(chart.inflow)}
                      fill="none"
                      stroke="#2563EB"
                      strokeWidth="3.5"
                      strokeLinecap="round"
                      strokeLinejoin="round"
                    />

                    <path
                      d={createLinePath(chart.outflow)}
                      fill="none"
                      stroke="#D97706"
                      strokeWidth="3.5"
                      strokeLinecap="round"
                      strokeLinejoin="round"
                    />

                    <path
                      d={createLinePath(chart.netFlow)}
                      fill="none"
                      stroke="#0F766E"
                      strokeWidth="3.5"
                      strokeLinecap="round"
                      strokeLinejoin="round"
                      strokeDasharray="7 4"
                    />

                    {[
                      { key: 'inflow', points: chart.inflow, color: '#2563EB' },
                      { key: 'outflow', points: chart.outflow, color: '#D97706' },
                      { key: 'net', points: chart.netFlow, color: '#0F766E' },
                    ].map((series) => (
                      <g key={series.key}>
                        {series.points.map((point, index) => (
                          <circle
                            key={`${series.key}-${index}`}
                            cx={point.x}
                            cy={point.y}
                            r="4.5"
                            fill="white"
                            stroke={series.color}
                            strokeWidth="2.5"
                          />
                        ))}
                      </g>
                    ))}

                    {chart.labels.map((item) => (
                      <text
                        key={item.index}
                        x={item.x}
                        y={chart.height - 19}
                        textAnchor="middle"
                        fontSize="10"
                        fontWeight="600"
                        fill="#64748B"
                      >
                        {item.label}
                      </text>
                    ))}
                  </svg>
                </div>
              ) : (
                <div className="flex flex-1 items-center justify-center p-5">
                  <EmptyState
                    title="No projection data"
                    description="No forecast periods are available for this selected range."
                  />
                </div>
              )}
            </div>

            <div className="flex min-w-0 flex-col overflow-hidden rounded-2xl border border-[#DCE5F0] bg-white shadow-sm">
              <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#E8EEF5] px-5 py-4">
                <div>
                  <h2 className="text-lg font-bold text-[#172B4D]">
                    Business anomaly alerts
                  </h2>
                  <p className="mt-1 text-sm text-[#64748B]">
                    Unusual historical financial patterns.
                  </p>
                </div>

                <Badge
                  status={forecast.anomalies.length ? 'warning' : 'success'}
                  label={
                    forecast.anomalies.length
                      ? `${forecast.anomalies.length} alerts`
                      : 'No alerts'
                  }
                />
              </div>

              <div className="flex flex-1 flex-col gap-3 p-5">
                {forecast.anomalies.length ? (
                  forecast.anomalies.map((anomaly, index) => (
                    <div
                      key={`${index}-${anomaly}`}
                      className="flex items-start gap-3 rounded-xl border border-[#F3D7B0] bg-[#FFFBF5] p-4"
                    >
                      <span className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-[#FEF0D9] font-bold text-[#B45309]">
                        !
                      </span>
                      <p className="text-sm leading-6 text-[#7C4A12]">
                        {anomaly}
                      </p>
                    </div>
                  ))
                ) : (
                  <div className="flex flex-1 items-start gap-3 rounded-xl border border-[#DCE5F0] bg-[#F8FAFC] p-4">
                    <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-[#E8F0FA] font-bold text-[#2563EB]">
                      OK
                    </span>
                    <div>
                      <p className="text-sm font-semibold text-[#172B4D]">
                        No unusual patterns detected
                      </p>
                      <p className="mt-1 text-xs leading-5 text-[#64748B]">
                        No anomalies were identified in the available historical records.
                      </p>
                    </div>
                  </div>
                )}
              </div>
            </div>
          </section>

          <section className="overflow-hidden rounded-2xl border border-[#DCE5F0] bg-white shadow-sm">
            <div className="flex flex-wrap items-center justify-between gap-4 border-b border-[#E8EEF5] px-5 py-4">
              <div>
                <h2 className="text-lg font-bold text-[#172B4D]">
                  Projection details
                </h2>
                <p className="mt-1 text-sm text-[#64748B]">
                  Detailed weekly estimates with statistical confidence ranges.
                </p>
              </div>

              <div className="flex flex-wrap gap-2">
                <Button
                  variant="secondary"
                  onClick={exportCsv}
                  isLoading={exporting}
                  disabled={!projections.length}
                >
                  Export CSV
                </Button>
                <Button
                  onClick={exportPdf}
                  disabled={!projections.length}
                >
                  Export PDF
                </Button>
              </div>
            </div>

            {projections.length ? (
              <div className="mx-auto w-full max-w-3xl px-4 py-3 sm:px-5">
                <div className="overflow-hidden rounded-xl border border-[#E8EEF5]">
                  <div className="hidden md:block">
                    <table className="w-full table-fixed text-left text-sm">
                      <thead>
                        <tr className="border-b border-[#E2E8F0] bg-[#F8FAFC] text-xs font-bold uppercase tracking-wide text-[#64748B]">
                          <th className="w-[17%] px-2.5 py-2.5">Date</th>
                          <th className="w-[19%] px-2.5 py-2.5">Inflow</th>
                          <th className="w-[19%] px-2.5 py-2.5">Outflow</th>
                          <th className="w-[21%] px-2.5 py-2.5">Net flow</th>
                          <th className="w-[24%] px-2.5 py-2.5">Confidence range</th>
                        </tr>
                      </thead>
                      <tbody>
                        {projections.map((item: CashFlowProjection, index) => {
                          const rowNet =
                            item.projectedInflow - item.projectedOutflow

                          return (
                            <tr
                              key={item.targetDate}
                              className={`border-b border-[#EDF1F6] last:border-0 transition hover:bg-[#F1F6FC] ${
                                index % 2 === 1 ? 'bg-[#FBFCFE]' : 'bg-white'
                              }`}
                            >
                              <td className="whitespace-nowrap px-2.5 py-2.5 font-semibold text-[#172B4D]">
                                {formatDate(item.targetDate)}
                              </td>
                              <td className="break-words px-2.5 py-2.5 font-semibold text-[#2563EB]">
                                {money(item.projectedInflow, currency)}
                              </td>
                              <td className="break-words px-2.5 py-2.5 font-semibold text-[#B45309]">
                                {money(item.projectedOutflow, currency)}
                              </td>
                              <td className={`break-words px-2.5 py-2.5 font-bold ${
                                rowNet < 0 ? 'text-[#DC2626]' : 'text-[#172B4D]'
                              }`}>
                                {money(rowNet, currency)}
                              </td>
                              <td className="break-words px-2.5 py-2.5 text-xs font-medium text-[#64748B]">
                                {money(item.confidenceLower, currency)}
                                {' – '}
                                {money(item.confidenceUpper, currency)}
                              </td>
                            </tr>
                          )
                        })}
                      </tbody>
                    </table>
                  </div>
                </div>

                <div className="space-y-2.5 md:hidden">
                  {projections.map((item: CashFlowProjection) => {
                    const rowNet =
                      item.projectedInflow - item.projectedOutflow

                    return (
                      <div
                        key={item.targetDate}
                        className="rounded-xl border border-[#E2E8F0] bg-[#F8FAFC] p-4"
                      >
                        <div className="mb-3 flex items-center justify-between gap-3 border-b border-[#E2E8F0] pb-3">
                          <p className="font-semibold text-[#172B4D]">
                            {formatDate(item.targetDate)}
                          </p>
                          <span className={`text-sm font-bold ${
                            rowNet < 0 ? 'text-[#DC2626]' : 'text-[#172B4D]'
                          }`}>
                            {money(rowNet, currency)}
                          </span>
                        </div>

                        <div className="grid grid-cols-2 gap-3">
                          <div>
                            <p className="text-xs text-[#64748B]">Inflow</p>
                            <p className="mt-1 break-words font-semibold text-[#2563EB]">
                              {money(item.projectedInflow, currency)}
                            </p>
                          </div>
                          <div>
                            <p className="text-xs text-[#64748B]">Outflow</p>
                            <p className="mt-1 break-words font-semibold text-[#B45309]">
                              {money(item.projectedOutflow, currency)}
                            </p>
                          </div>
                          <div className="col-span-2 border-t border-[#E2E8F0] pt-3">
                            <p className="text-xs text-[#64748B]">Confidence range</p>
                            <p className="mt-1 break-words text-xs font-medium text-[#64748B]">
                              {money(item.confidenceLower, currency)}
                              {' – '}
                              {money(item.confidenceUpper, currency)}
                            </p>
                          </div>
                        </div>
                      </div>
                    )
                  })}
                </div>
              </div>
            ) : (
              <div className="p-6">
                <EmptyState
                  title="No forecast periods"
                  description="Try a longer forecast period or recalculate your forecast."
                />
              </div>
            )}
          </section>
        </>
      )}
    </div>
  )
}
