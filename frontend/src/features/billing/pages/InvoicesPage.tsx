import { useEffect, useMemo, useState } from 'react'
import { Badge, Button, DataTable, Dialog, EmptyState, Feedback, Input, MetricCard, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, money, navigateTo } from '../utils'

interface Invoice {
  id: number
  invoiceNumber: string
  clientId: number
  clientName: string
  issueDate: string
  dueDate: string
  status: 'DRAFT' | 'SENT' | 'PARTIALLY_PAID' | 'PAID' | 'OVERDUE' | 'CANCELLED'
  subtotal: number
  discountTotal: number
  taxTotal: number
  grandTotal: number
  amountPaid: number
  amountDue: number
  notes: string | null
  items: Array<{ description: string; quantity: number; unitPrice: number; lineTotal: number }>
}

const statuses = ['DRAFT', 'SENT', 'PARTIALLY_PAID', 'PAID', 'OVERDUE', 'CANCELLED']

function badgeStatus(status: Invoice['status']): 'success' | 'warning' | 'error' | 'neutral' {
  if (status === 'PAID') return 'success'
  if (status === 'OVERDUE' || status === 'CANCELLED') return 'error'
  if (status === 'PARTIALLY_PAID') return 'warning'
  return 'neutral'
}

export function InvoicesPage() {
  const { user } = useAuth()
  const currency = user?.currency ?? 'USD'
  const [invoices, setInvoices] = useState<Invoice[]>([])
  const [statusFilter, setStatusFilter] = useState('')
  const [statusDraft, setStatusDraft] = useState('')
  const [selectedInvoice, setSelectedInvoice] = useState<Invoice | null>(null)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [isLoading, setIsLoading] = useState(false)

  const loadInvoices = async () => {
    const { data } = await api.get<Invoice[]>('/invoices', {
      params: statusFilter ? { status: statusFilter } : {},
    })
    setInvoices(data)
  }

  useEffect(() => {
    api.get<Invoice[]>('/invoices', {
      params: statusFilter ? { status: statusFilter } : {},
    })
      .then(({ data }) => setInvoices(data))
      .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
  }, [statusFilter])

  const metrics = useMemo(() => invoices.reduce((result, invoice) => {
    if (invoice.status !== 'CANCELLED' && invoice.status !== 'DRAFT') {
      result.outstanding += Number(invoice.amountDue)
    }
    if (invoice.status === 'PAID') result.paid += Number(invoice.grandTotal)
    if (invoice.status === 'OVERDUE') result.overdue += 1
    return result
  }, { outstanding: 0, paid: 0, overdue: 0 }), [invoices])

  const sendInvoice = async (invoice: Invoice) => {
    setError('')
    setMessage('')
    setIsLoading(true)
    try {
      await api.post(`/invoices/${invoice.id}/send`)
      await loadInvoices()
      setMessage(`Invoice ${invoice.invoiceNumber} was sent.`)
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const downloadPdf = async (invoice: Invoice) => {
    setError('')
    try {
      const { data } = await api.get<Blob>(`/invoices/${invoice.id}/pdf`, { responseType: 'blob' })
      const url = URL.createObjectURL(data)
      const link = document.createElement('a')
      link.href = url
      link.download = `${invoice.invoiceNumber}.pdf`
      link.click()
      URL.revokeObjectURL(url)
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeading
        title="Invoices"
        subtitle="Review balances, send invoices, and download PDFs."
        action={<Button onClick={() => navigateTo('/invoices/new')}>Create invoice</Button>}
      />
      {error && <Feedback type="error" message={error} />}
      {message && <Feedback type="success" message={message} />}
      <div className="grid gap-4 sm:grid-cols-3">
        <MetricCard label="Open balance" value={money(metrics.outstanding, currency)} context="Visible invoices excluding drafts and cancellations" />
        <MetricCard label="Paid" value={money(metrics.paid, currency)} context="Paid invoice totals" />
        <MetricCard label="Overdue" value={metrics.overdue} context="Past-due invoices" />
      </div>
      <datalist id="invoice-status-options">{statuses.map((status) => <option key={status} value={status} />)}</datalist>
      <div className="flex items-end gap-3">
        <Input
          label="Filter by status"
          list="invoice-status-options"
          value={statusDraft}
          onChange={(event) => setStatusDraft(event.target.value.toUpperCase())}
          placeholder="All statuses"
        />
        <Button type="button" variant="secondary" onClick={() => {
          if (statusDraft && !statuses.includes(statusDraft)) {
            setError(`Choose one of: ${statuses.join(', ')}`)
            return
          }
          setError('')
          setStatusFilter(statusDraft)
        }}>Apply filter</Button>
        <Button type="button" variant="secondary" onClick={() => {
          setStatusDraft('')
          setStatusFilter('')
          setError('')
        }}>Clear</Button>
      </div>
      {invoices.length === 0 ? (
        <EmptyState title="No invoices found" description="Create an invoice or change the status filter." action={<Button onClick={() => navigateTo('/invoices/new')}>Create invoice</Button>} />
      ) : (
        <DataTable headers={['Invoice', 'Client', 'Issued', 'Due', 'Status', 'Total', 'Amount due', 'Actions']}>
          {invoices.map((invoice) => (
            <tr key={invoice.id}>
              <td className="px-4 py-3 font-medium">{invoice.invoiceNumber}</td>
              <td className="px-4 py-3">{invoice.clientName}</td>
              <td className="px-4 py-3">{invoice.issueDate}</td>
              <td className="px-4 py-3">{invoice.dueDate}</td>
              <td className="px-4 py-3"><Badge status={badgeStatus(invoice.status)} label={invoice.status} /></td>
              <td className="px-4 py-3">{money(invoice.grandTotal, currency)}</td>
              <td className="px-4 py-3">{money(invoice.amountDue, currency)}</td>
              <td className="px-4 py-3">
                <div className="flex flex-wrap gap-2">
                  <Button variant="secondary" onClick={() => setSelectedInvoice(invoice)}>View</Button>
                  {invoice.status !== 'PAID' && invoice.status !== 'CANCELLED' && (
                    <Button variant="invite" isLoading={isLoading} onClick={() => void sendInvoice(invoice)}>Send</Button>
                  )}
                  <Button variant="secondary" onClick={() => void downloadPdf(invoice)}>PDF</Button>
                </div>
              </td>
            </tr>
          ))}
        </DataTable>
      )}
      <Dialog
        open={selectedInvoice !== null}
        onOpenChange={(open) => { if (!open) setSelectedInvoice(null) }}
        title={selectedInvoice?.invoiceNumber ?? 'Invoice'}
        description={selectedInvoice ? `${selectedInvoice.clientName} · ${selectedInvoice.status}` : ''}
      >
        {selectedInvoice && (
          <div className="space-y-4">
            <DataTable headers={['Description', 'Qty', 'Unit price', 'Total']}>
              {selectedInvoice.items.map((item, index) => (
                <tr key={`${item.description}-${index}`}>
                  <td className="px-4 py-3">{item.description}</td>
                  <td className="px-4 py-3">{item.quantity}</td>
                  <td className="px-4 py-3">{money(item.unitPrice, currency)}</td>
                  <td className="px-4 py-3">{money(item.lineTotal, currency)}</td>
                </tr>
              ))}
            </DataTable>
            <div className="space-y-1 text-right text-sm">
              <p>Subtotal: {money(selectedInvoice.subtotal, currency)}</p>
              <p>Discount: -{money(selectedInvoice.discountTotal, currency)}</p>
              <p>Tax: {money(selectedInvoice.taxTotal, currency)}</p>
              <p className="font-bold text-text">Grand total: {money(selectedInvoice.grandTotal, currency)}</p>
              {selectedInvoice.notes && <p className="pt-2 text-left text-muted">{selectedInvoice.notes}</p>}
            </div>
          </div>
        )}
      </Dialog>
    </div>
  )
}
