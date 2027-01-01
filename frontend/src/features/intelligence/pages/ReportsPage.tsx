
import { useEffect, useMemo, useState } from 'react'
import {
  Button,
  EmptyState,
  Feedback,
  Input,
} from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../../billing/utils'
import type { FinancialReport } from '../types'

const reportOptions = [
  {
    value: 'INCOME_STATEMENT',
    label: 'Cash receipts and recorded expenses',
    description: 'Revenue and expenses',
    icon: '↗',
  },
  {
    value: 'TAX_SUMMARY',
    label: 'Tax Summary',
    description: 'Taxable amounts and VAT',
    icon: '%',
  },
  {
    value: 'AGING_REPORT',
    label: 'Invoice Aging',
    description: 'Outstanding payments',
    icon: '◷',
  },
] as const

type ReportType = typeof reportOptions[number]['value']

const agingCategories = [
  { key: '0-30', label: '1–30 days', color: 'bg-emerald-400' },
  { key: '31-60', label: '31–60 days', color: 'bg-amber-400' },
  { key: '61-90', label: '61–90 days', color: 'bg-orange-400' },
  { key: '90+', label: '90+ days', color: 'bg-rose-400' },
] as const

function currentDate() {
  return new Date().toISOString().slice(0, 10)
}

function beginningOfYear() {
  return `${new Date().getFullYear()}-01-01`
}

function formatColumn(column: string) {
  return column
    .replace(/([A-Z])/g, ' $1')
    .replace(/^./, (character) => character.toUpperCase())
}

function displayValue(
  value: string | number | null,
  column: string,
  currency: string,
) {
  if (value === null || value === undefined || value === '') return '—'

  if (column === 'taxRate' && typeof value === 'number') {
    return `${value}%`
  }

  if (
    typeof value === 'number' &&
    /amount|revenue|expense|subtotal|taxcollected|income|receipt|invoicedtax|netcash/i.test(column)
  ) {
    return money(value, currency)
  }

  return String(value)
}

export function ReportsPage() {
  const { user } = useAuth()
  const currency = user?.currency ?? 'USD'

  const [type, setType] = useState<ReportType>('INCOME_STATEMENT')
  const [from, setFrom] = useState(beginningOfYear())
  const [to, setTo] = useState(currentDate())
  const [asOfDate, setAsOfDate] = useState(currentDate())
  const [branchId, setBranchId] = useState('')
  const [branches, setBranches] = useState<Array<{ id: number; name: string }>>([])
  const [report, setReport] = useState<FinancialReport | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const [exporting, setExporting] = useState(false)

  const loadReport = async () => {
    setError('')

    if (!from || !to || from > to) {
      setError('Please select a valid date range.')
      return
    }

    if (type === 'AGING_REPORT' && !asOfDate) {
      setError('Please select a valid as-of date.')
      return
    }

    setLoading(true)

    try {
      const { data } = await api.get<FinancialReport>(`/reports/${type}`, {
        params: {
          from,
          to: type === 'AGING_REPORT' ? asOfDate : to,
          branchId: branchId ? Number(branchId) : undefined,
        },
      })

      setReport(data)
    } catch (requestError: unknown) {
      setReport(null)
      setError(billingErrorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    api.get<Array<{ id: number; name: string }>>('/org/branches')
      .then(({ data }) => setBranches(data))
      .catch(() => setBranches([]))

    api.get<FinancialReport>('/reports/INCOME_STATEMENT', {
      params: {
        from: beginningOfYear(),
        to: currentDate(),
      },
    })
      .then(({ data }) => setReport(data))
      .catch((requestError: unknown) =>
        setError(billingErrorMessage(requestError)),
      )
  }, [])

  const columns = useMemo(
    () => report?.rows[0] ? Object.keys(report.rows[0]) : [],
    [report],
  )

  const reportTitle =
    reportOptions.find((option) => option.value === type)?.label ??
    'Financial Report'

  const exportCsv = async () => {
    setError('')

    if (!from || !to || from > to) {
      setError('Please select a valid date range.')
      return
    }

    if (type === 'AGING_REPORT' && !asOfDate) {
      setError('Please select a valid as-of date.')
      return
    }

    setExporting(true)

    try {
      const { data } = await api.get<Blob>(
        `/reports/${type}/export-csv`,
        {
          params: {
            from,
            to: type === 'AGING_REPORT' ? asOfDate : to,
            branchId: branchId ? Number(branchId) : undefined,
          },
          responseType: 'blob',
        },
      )

      const url = URL.createObjectURL(data)
      const link = document.createElement('a')
      link.href = url
      link.download = `${type.toLowerCase()}.csv`
      document.body.appendChild(link)
      link.click()
      link.remove()
      URL.revokeObjectURL(url)
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    } finally {
      setExporting(false)
    }
  }

  const exportPdf = () => {
    setError('')

    const reportContent = document.querySelector(
      '.reports-page > section:has(.reports-export-actions)',
    )

    if (!reportContent) {
      setError('Please generate a report before exporting PDF.')
      return
    }

    const printWindow = window.open('', '_blank', 'width=1200,height=850')

    if (!printWindow) {
      setError('Please allow pop-ups in your browser to export the PDF.')
      return
    }

    const styleLinks = Array.from(
      document.querySelectorAll<HTMLLinkElement>('link[rel="stylesheet"]'),
    )
      .map((link) => {
        const href = new URL(link.href, window.location.href).href
        return `<link rel="stylesheet" href="${href}">`
      })
      .join('\n')

    const inlineStyles = Array.from(
      document.querySelectorAll<HTMLStyleElement>('style'),
    )
      .map((style) => style.outerHTML)
      .join('\n')

    printWindow.document.open()
    printWindow.document.write(`
      <!DOCTYPE html>
      <html lang="en">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport" content="width=device-width, initial-scale=1.0">
          <base href="${window.location.origin}/">
          <title>${reportTitle} - Financial Report</title>

          ${styleLinks}
          ${inlineStyles}

          <style>
            @page {
              size: A4 landscape;
              margin: 10mm;
            }

            html, body {
              margin: 0;
              padding: 0;
              width: 100%;
              background: #ffffff !important;
              color: #1e293b;
              -webkit-print-color-adjust: exact !important;
              print-color-adjust: exact !important;
            }

            body {
              font-family: Arial, Helvetica, sans-serif;
              padding: 10px;
            }

            .reports-page {
              width: 100% !important;
              max-width: none !important;
              margin: 0 !important;
              padding: 0 !important;
            }

            .reports-export-actions {
              display: none !important;
            }

            .reports-page .md\\:hidden {
              display: none !important;
            }

            .reports-page .md\\:block {
              display: block !important;
            }

            .reports-page .lg\\:grid-cols-2 {
              display: grid !important;
              grid-template-columns: minmax(0, 1fr) minmax(0, 1fr) !important;
              gap: 14px !important;
              align-items: stretch !important;
            }

            .reports-page .grid {
              grid-template-columns: repeat(2, minmax(0, 1fr)) !important;
            }

            .reports-page table {
              display: table !important;
              width: 100% !important;
              table-layout: auto !important;
              border-collapse: collapse !important;
            }

            .reports-page thead {
              display: table-header-group !important;
            }

            .reports-page tr {
              break-inside: avoid;
              page-break-inside: avoid;
            }

            .reports-page th,
            .reports-page td {
              padding: 7px !important;
              overflow-wrap: anywhere;
            }

            .reports-page section {
              break-inside: avoid;
              page-break-inside: avoid;
            }

            .reports-page .overflow-hidden {
              overflow: visible !important;
            }

            .reports-page .shadow-sm {
              box-shadow: none !important;
            }

            button {
              display: none !important;
            }

            @media print {
              body {
                padding: 0;
              }
            }
          </style>
        </head>

        <body>
          <main class="reports-page">
            ${reportContent.outerHTML}
          </main>

          <script>
            window.addEventListener('load', function () {
              setTimeout(function () {
                window.focus();
                window.print();
              }, 1200);
            });

            window.addEventListener('afterprint', function () {
              window.close();
            });
          </script>
        </body>
      </html>
    `)

    printWindow.document.close()
  }

  const renderRecords = () => {
    if (!report || report.rows.length === 0 || columns.length === 0) {
      return (
        <EmptyState
          title={type === 'AGING_REPORT' ? 'No overdue invoices' : 'No report records'}
          description="No matching records were found for the selected reporting period."
        />
      )
    }

    return (
      <>
        <div className="grid gap-3 md:hidden">
          {report.rows.map((row, index) => (
            <article
              key={index}
              className="rounded-card border border-border bg-surface p-4"
            >
              {columns.map((column, columnIndex) => {
                const rowCurrency =
                  typeof row.currency === 'string' &&
                  /^[A-Z]{3}$/.test(row.currency)
                    ? row.currency
                    : currency

                return (
                  <div
                    key={column}
                    className={`flex items-start justify-between gap-3 py-2 ${
                      columnIndex !== columns.length - 1
                        ? 'border-b border-border'
                        : ''
                    }`}
                  >
                    <span className="text-xs font-medium text-muted">
                      {formatColumn(column)}
                    </span>
                    <span className="max-w-[60%] break-words text-right text-sm font-semibold text-text">
                      {displayValue(row[column], column, rowCurrency)}
                    </span>
                  </div>
                )
              })}
            </article>
          ))}
        </div>

        <div className="hidden overflow-hidden rounded-card border border-border md:block">
          <table className="w-full table-fixed text-left text-sm">
            <thead className="bg-[#DCE8F7] text-text">
              <tr>
                {columns.map((column) => (
                  <th
                    key={column}
                    className="break-words px-3 py-3 text-xs font-semibold sm:px-4"
                  >
                    {formatColumn(column)}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {report.rows.map((row, index) => {
                const rowCurrency =
                  typeof row.currency === 'string' &&
                  /^[A-Z]{3}$/.test(row.currency)
                    ? row.currency
                    : currency

                return (
                  <tr
                    key={index}
                    className={`border-t border-border transition-colors hover:bg-activeSurface ${
                      index % 2 === 0 ? 'bg-surface' : 'bg-canvas'
                    }`}
                  >
                    {columns.map((column) => (
                      <td
                        key={column}
                        className="break-words px-3 py-3 text-sm text-text sm:px-4"
                      >
                        {displayValue(row[column], column, rowCurrency)}
                      </td>
                    ))}
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      </>
    )
  }

  const renderFinancialHighlights = () => {
    if (!report || type === 'AGING_REPORT') return null

    const entries = Object.entries(report.totals ?? {})

    return (
      <section className="flex h-full min-w-0 flex-col rounded-card border border-[#C8D8ED] bg-[#EAF0FA] p-5 shadow-sm">
        <div className="mb-4">
          <h3 className="text-base font-semibold text-text">
            Financial Summary
          </h3>
          <p className="mt-1 text-xs text-muted">
            Key figures for the selected period.
          </p>
        </div>

        <div className="flex flex-1 flex-col gap-3">
          {entries.map(([key, value]) => {
            const totalCurrency = /^[A-Z]{3} /.test(key)
              ? key.slice(0, 3)
              : currency

            return (
              <div
                key={key}
                className="flex min-h-[100px] flex-1 flex-col justify-between rounded-card border border-[#D3E0F0] bg-[#F5F8FD] p-4 shadow-sm"
              >
                <p className="text-sm font-semibold text-text">
                  {formatColumn(key)}
                </p>
                <p className="mt-3 break-words text-xl font-semibold text-primary">
                  {money(value, totalCurrency)}
                </p>
              </div>
            )
          })}
        </div>
      </section>
    )
  }

  const renderAgingSummary = () => {
    if (!report) return null

    const agingTotal = report.totals?.totalOutstanding ?? 0

    return (
      <section className="flex h-full min-w-0 flex-col rounded-card border border-[#C8D8ED] bg-[#EAF0FA] p-5 shadow-sm">
        <div className="flex items-center justify-between gap-3">
          <div>
            <p className="text-xs font-semibold text-muted">
              PAYMENT OVERVIEW
            </p>
            <h3 className="mt-1 text-base font-semibold text-text">
              Aging Summary
            </h3>
          </div>
          <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-[#DCE8F7] text-xl text-primary">
            ◷
          </div>
        </div>

        <div className="mt-5 rounded-card border border-[#D3E0F0] bg-[#F5F8FD] p-4">
          <p className="text-xs font-medium text-muted">
            Total Outstanding
          </p>
          <p className="mt-2 break-words text-xl font-semibold text-primary">
            {money(agingTotal, currency)}
          </p>
          <p className="mt-2 text-xs text-muted">
            Total overdue invoice balance
          </p>
        </div>

        <div className="mt-5 flex-1 space-y-5">
          {agingCategories.map((category) => {
            const amount = report.totals?.[category.key] ?? 0
            const percentage =
              agingTotal > 0 ? (amount / agingTotal) * 100 : 0

            return (
              <div key={category.key}>
                <div className="mb-2 flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <span
                      className={`h-2.5 w-2.5 rounded-full ${category.color}`}
                    />
                    <span className="text-sm font-semibold text-text">
                      {category.label}
                    </span>
                  </div>
                  <span className="text-sm font-semibold text-text">
                    {money(amount, currency)}
                  </span>
                </div>

                <div className="h-2 overflow-hidden rounded-full bg-[#D3E0F0]">
                  <div
                    className={`h-full rounded-full ${category.color}`}
                    style={{
                      width: `${Math.min(percentage, 100)}%`,
                    }}
                  />
                </div>

                <p className="mt-1 text-right text-xs text-muted">
                  {percentage.toFixed(1)}%
                </p>
              </div>
            )
          })}
        </div>

        <div className="mt-5 rounded-lg border border-[#D3E0F0] bg-[#F5F8FD] p-3">
          <p className="text-xs leading-5 text-muted">
            Balances are grouped using overdue periods calculated by the reporting service.
          </p>
        </div>
      </section>
    )
  }

  return (
    <div className="reports-page mx-auto max-w-7xl space-y-5 pb-6">
      <section className="relative overflow-hidden rounded-card border border-[#C8D8ED] bg-[#EAF0FA] p-5 shadow-sm sm:p-6">
        <div className="pointer-events-none absolute -right-12 -top-20 h-64 w-64 rounded-full border-[35px] border-[#DCE8F7]" />
        <div className="pointer-events-none absolute -bottom-28 right-36 h-64 w-64 rounded-full bg-[#DCE8F7]" />

        <div className="relative z-10 flex flex-col justify-between gap-4 sm:flex-row sm:items-center">
          <div className="max-w-xl">
            <div className="mb-3 inline-flex items-center gap-2 rounded-full border border-[#C8D8ED] bg-[#F5F8FD] px-3 py-1.5 text-xs font-semibold text-primary">
              <span className="h-2 w-2 rounded-full bg-emerald-400" />
              FINANCIAL INTELLIGENCE
            </div>
            <h1 className="text-xl font-semibold text-text sm:text-2xl">
              Financial Reports
            </h1>
            <p className="mt-2 text-sm leading-6 text-muted">
              Understand your business performance with clear financial insights and reports.
            </p>
          </div>

          <div className="flex shrink-0 items-center gap-3 rounded-lg border border-[#C8D8ED] bg-[#F5F8FD] px-4 py-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-[#DCE8F7] text-xl text-primary">
              ▤
            </div>
            <div>
              <p className="text-xl font-semibold text-text">03</p>
              <p className="text-xs text-muted">Available reports</p>
            </div>
          </div>
        </div>
      </section>

      <section>
        <div className="mb-3">
          <h2 className="text-base font-semibold text-text">
            Explore reports
          </h2>
          <p className="mt-1 text-sm text-muted">
            Choose the financial information you want to view.
          </p>
        </div>

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
          {reportOptions.map((option) => {
            const selected = type === option.value

            return (
              <button
                key={option.value}
                type="button"
                aria-pressed={selected}
                onClick={() => {
                  setType(option.value)
                  setReport(null)
                  setError('')
                }}
                className={`relative flex min-w-0 items-center gap-3 overflow-hidden rounded-card border p-4 text-left transition-all duration-200 hover:-translate-y-0.5 hover:shadow-md ${
                  selected
                    ? 'border-[#C8D8ED] bg-[#EAF0FA] shadow-sm'
                    : 'border-border bg-surface hover:border-[#9AAFC9]'
                }`}
              >
                {selected && (
                  <span className="absolute bottom-0 left-0 top-0 w-1 bg-primary" />
                )}

                <span
                  className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-lg text-xl font-semibold ${
                    selected
                      ? 'bg-[#DCE8F7] text-primary'
                      : 'bg-activeSurface text-primary'
                  }`}
                >
                  {option.icon}
                </span>

                <span className="min-w-0 flex-1">
                  <span className="block text-sm font-semibold text-text">
                    {option.label}
                  </span>
                  <span className="mt-1 block text-xs text-muted">
                    {option.description}
                  </span>
                </span>

                <span className="shrink-0 text-sm font-semibold text-muted">
                  {selected ? '✓' : '→'}
                </span>
              </button>
            )
          })}
        </div>
      </section>

      <section className="rounded-card border border-border bg-surface p-4 shadow-sm sm:p-5">
        <div className="flex flex-col gap-4 lg:flex-row lg:items-end">
          <div className="flex-1">
            <p className="text-sm font-semibold text-text">
              Reporting period
            </p>
            <p className="mt-1 text-xs text-muted">
              Choose the date range and branch for your report.
            </p>
          </div>

          <div className="grid flex-[2] grid-cols-1 gap-3 sm:grid-cols-2">
            <Input
              label="From"
              type="date"
              value={from}
              onChange={(event) => setFrom(event.target.value)}
            />
            <Input
              label="To"
              type="date"
              value={to}
              onChange={(event) => setTo(event.target.value)}
            />

            {type === 'AGING_REPORT' && (
              <Input
                label="As-of date"
                type="date"
                value={asOfDate}
                onChange={(event) => setAsOfDate(event.target.value)}
              />
            )}

            {branches.length > 1 && (
              <label className="flex flex-col gap-1.5 text-sm font-medium text-text">
                Branch
                <select
                  value={branchId}
                  onChange={(event) => setBranchId(event.target.value)}
                  className="h-[45px] rounded-input border border-border bg-surface px-3.5 text-sm"
                >
                  <option value="">All permitted branches</option>
                  {branches.map((branch) => (
                    <option key={branch.id} value={branch.id}>
                      {branch.name}
                    </option>
                  ))}
                </select>
              </label>
            )}
          </div>

          <div className="shrink-0">
            <Button
              onClick={() => void loadReport()}
              isLoading={loading}
              loadingText="Generating..."
            >
              Generate Report
            </Button>
          </div>
        </div>
      </section>

      {error && <Feedback type="error" message={error} />}

      {report && (
        <section className="space-y-5">
          <div className="flex flex-col justify-between gap-4 border-b border-border pb-4 sm:flex-row sm:items-end">
            <div>
              <p className="text-xs font-semibold text-primary">
                REPORT OVERVIEW
              </p>
              <h2 className="mt-1 text-lg font-semibold text-text sm:text-xl">
                {reportTitle}
              </h2>
              <p className="mt-1 text-xs text-muted">
                {from} to {type === 'AGING_REPORT' ? asOfDate : to}
                <span className="mx-2">|</span>
                Generated {new Date(report.generatedAt).toLocaleString()}
              </p>
            </div>

            <div className="reports-export-actions flex flex-wrap gap-2">
              <Button
                variant="secondary"
                onClick={() => void exportCsv()}
                isLoading={exporting}
                loadingText="Exporting..."
              >
                ↓ Export CSV
              </Button>
              <Button onClick={exportPdf}>↓ Export PDF</Button>
            </div>
          </div>

          {type !== 'AGING_REPORT' && (
            <div className="grid grid-cols-1 items-stretch gap-4 lg:grid-cols-2">
              <div className="min-w-0">
                {renderFinancialHighlights()}
              </div>

              <section className="flex min-w-0 flex-col rounded-card border border-[#C8D8ED] bg-[#EAF0FA] p-5 shadow-sm">
                <div className="mb-4 flex items-center justify-between gap-3">
                  <div>
                    <h3 className="text-base font-semibold text-text">
                      Detailed Breakdown
                    </h3>
                    <p className="mt-1 text-xs text-muted">
                      Records for the selected reporting period.
                    </p>
                  </div>
                  <span className="rounded-full bg-[#DCE8F7] px-3 py-1 text-xs font-semibold text-primary">
                    {report.rows.length} records
                  </span>
                </div>
                <div className="flex-1">
                  {renderRecords()}
                </div>
              </section>
            </div>
          )}

          {type === 'AGING_REPORT' && (
            <div className="grid grid-cols-1 items-stretch gap-4 lg:grid-cols-2">
              <div className="min-w-0">
                {renderAgingSummary()}
              </div>

              <section className="flex min-w-0 flex-col rounded-card border border-[#C8D8ED] bg-[#EAF0FA] p-5 shadow-sm">
                <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <h3 className="text-base font-semibold text-text">
                      Outstanding Invoices
                    </h3>
                    <p className="mt-1 text-xs text-muted">
                      Detailed overdue invoice records.
                    </p>
                  </div>
                  <span className="rounded-full bg-[#DCE8F7] px-3 py-1 text-xs font-semibold text-primary">
                    {report.rows.length} invoices
                  </span>
                </div>

                <div className="flex-1">
                  {renderRecords()}
                </div>
              </section>
            </div>
          )}
        </section>
      )}

      {!report && !error && !loading && (
        <section className="flex flex-col items-center justify-center rounded-card border border-dashed border-border bg-surface px-5 py-10 text-center">
          <div className="flex h-14 w-14 items-center justify-center rounded-xl bg-activeSurface text-2xl font-semibold text-primary">
            ▤
          </div>
          <h3 className="mt-4 text-base font-semibold text-text">
            Your financial insights are ready
          </h3>
          <p className="mt-2 max-w-md text-sm leading-6 text-muted">
            Select one of the three report types above and generate a report to explore your organization's financial information.
          </p>
        </section>
      )}
    </div>
  )
}
