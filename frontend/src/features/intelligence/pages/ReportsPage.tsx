import { useEffect, useMemo, useState } from 'react'
import { Button, DataTable, EmptyState, Feedback, Input, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../../billing/utils'
import type { FinancialReport } from '../types'

const reportOptions = [
  { value: 'INCOME_STATEMENT', label: 'Income statement' },
  { value: 'TAX_SUMMARY', label: 'Tax summary' },
  { value: 'AGING_REPORT', label: 'Invoice aging' },
] as const

type ReportType = typeof reportOptions[number]['value']

function currentDate() {
  return new Date().toISOString().slice(0, 10)
}

function beginningOfYear() {
  return `${new Date().getFullYear()}-01-01`
}

export function ReportsPage() {
  const { user } = useAuth()
  const currency = user?.currency ?? 'USD'
  const [type, setType] = useState<ReportType>('INCOME_STATEMENT')
  const [from, setFrom] = useState(beginningOfYear)
  const [to, setTo] = useState(currentDate)
  const [report, setReport] = useState<FinancialReport | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)

  const loadReport = async () => {
    setError('')
    setLoading(true)
    try {
      const { data } = await api.get<FinancialReport>(`/reports/${type}`, { params: { from, to } })
      setReport(data)
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    api.get<FinancialReport>('/reports/INCOME_STATEMENT', { params: { from: beginningOfYear(), to: currentDate() } })
      .then(({ data }) => setReport(data))
      .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
  }, [])

  const columns = useMemo(() => report?.rows[0] ? Object.keys(report.rows[0]) : [], [report])

  const exportCsv = async () => {
    setError('')
    try {
      const { data } = await api.get<Blob>(`/reports/${type}/export-csv`, {
        params: { from, to },
        responseType: 'blob',
      })
      const url = URL.createObjectURL(data)
      const link = document.createElement('a')
      link.href = url
      link.download = `${type.toLowerCase()}.csv`
      link.click()
      URL.revokeObjectURL(url)
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeading title="Financial reports" subtitle="Generate organization-scoped statements and aging reports." />
      <section className="grid gap-4 rounded-card border border-border bg-surface p-5 md:grid-cols-4 md:items-end">
        <label className="flex flex-col gap-1.5 text-sm font-medium text-text">
          Report type
          <select value={type} onChange={(event) => setType(event.target.value as ReportType)}
            className="h-[45px] rounded-input border border-border bg-surface px-3.5 text-sm">
            {reportOptions.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
          </select>
        </label>
        <Input label="From" type="date" value={from} onChange={(event) => setFrom(event.target.value)} />
        <Input label="To" type="date" value={to} onChange={(event) => setTo(event.target.value)} />
        <Button onClick={() => void loadReport()} isLoading={loading} loadingText="Generating...">Generate report</Button>
      </section>
      {error && <Feedback type="error" message={error} />}
      {report && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <p className="text-sm text-muted">Generated {new Date(report.generatedAt).toLocaleString()}</p>
            <Button variant="secondary" onClick={() => void exportCsv()}>Export CSV</Button>
          </div>
          {report.rows.length && columns.length
            ? <DataTable headers={columns.map((column) => column.replace(/([A-Z])/g, ' $1'))}>
              {report.rows.map((row, index) => (
                <tr key={index}>
                  {columns.map((column) => (
                    <td key={column} className="px-4 py-3">
                      {column === 'taxRate' && typeof row[column] === 'number'
                        ? `${row[column]}%`
                        : typeof row[column] === 'number' && /amount|revenue|expense|subtotal|taxcollected|income/i.test(column)
                          ? money(row[column], currency)
                          : row[column] ?? '—'}
                    </td>
                  ))}
                </tr>
              ))}
            </DataTable>
            : <EmptyState title="No report rows" description="No matching transactions were found for the selected date range." />}
          <section className="flex flex-wrap gap-3">
            {Object.entries(report.totals).map(([label, value]) => (
              <div key={label} className="rounded-input border border-border bg-surface px-4 py-3">
                <span className="block text-xs uppercase text-muted">{label}</span>
                <strong className="text-sm text-text">{money(value, currency)}</strong>
              </div>
            ))}
          </section>
        </div>
      )}
    </div>
  )
}
