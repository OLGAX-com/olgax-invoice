/**
 * Invoices Page component/module.
 * Props are declared by the component types in this module.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Badge, Button, DataTable, Dialog, EmptyState, Feedback, Input, MetricCard, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../utils'

interface Invoice {
  id: number
  invoiceNumber: string
  clientId: number
  clientName: string
  issueDate: string
  dueDate: string
  overdue: boolean
  currency: string | null
  published: boolean
  deliveryStatus: string | null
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

interface InvoicePage {
  content: Invoice[]
  totalPages: number
  totalElements: number
}

function badgeStatus(status: Invoice['status']): 'success' | 'warning' | 'error' | 'neutral' {
  if (status === 'PAID') return 'success'
  if (status === 'OVERDUE' || status === 'CANCELLED') return 'error'
  if (status === 'PARTIALLY_PAID') return 'warning'
  return 'neutral'
}

export function InvoicesPage() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const currency = user?.currency ?? 'USD'
  const [invoices, setInvoices] = useState<Invoice[]>([])
  const [statusFilter, setStatusFilter] = useState('')
  const [statusDraft, setStatusDraft] = useState('')
  const [searchDraft, setSearchDraft] = useState('')
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const [totalPages, setTotalPages] = useState(0)
  const [totalElements, setTotalElements] = useState(0)
  const [voiding, setVoiding] = useState<Invoice | null>(null)
  const [voidReason, setVoidReason] = useState('')
  const [selectedInvoice, setSelectedInvoice] = useState<Invoice | null>(null)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [isLoading, setIsLoading] = useState(false)

  const loadInvoices = async () => {
    const { data } = await api.get<InvoicePage>('/invoices/page', {
      params: { status: statusFilter || undefined, search: search || undefined, page },
    })
    setInvoices(data.content)
    setTotalPages(data.totalPages)
    setTotalElements(data.totalElements)
  }

  useEffect(() => {
    api.get<InvoicePage>('/invoices/page', {
      params: { status: statusFilter || undefined, search: search || undefined, page },
    })
      .then(({ data }) => {
        setInvoices(data.content)
        setTotalPages(data.totalPages)
        setTotalElements(data.totalElements)
      })
      .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
  }, [statusFilter, search, page])

  useEffect(() => {
    const refresh = () => {
      void api.get<InvoicePage>('/invoices/page', {
        params: { status: statusFilter || undefined, search: search || undefined, page },
      }).then(({ data }) => {
        setInvoices(data.content)
        setTotalPages(data.totalPages)
        setTotalElements(data.totalElements)
      }).catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
    }
    const interval = window.setInterval(refresh, 15000)
    const refreshOnFocus = () => refresh()
    window.addEventListener('focus', refreshOnFocus)
    return () => {
      window.clearInterval(interval)
      window.removeEventListener('focus', refreshOnFocus)
    }
  }, [statusFilter, search, page])

  const metrics = useMemo(() => invoices.reduce((result, invoice) => {
    if (invoice.status !== 'CANCELLED' && invoice.status !== 'DRAFT') {
      result.outstanding += Number(invoice.amountDue)
    }
    if (invoice.status === 'PAID') result.paid += Number(invoice.grandTotal)
    if (invoice.overdue) result.overdue += 1
    return result
  }, { outstanding: 0, paid: 0, overdue: 0 }), [invoices])

  const invoiceAction = async (invoice: Invoice, action: 'issue' | 'send' | 'publish' | 'record-delivery') => {
    setError('')
    setMessage('')
    setIsLoading(true)
    try {
      await api.post(`/invoices/${invoice.id}/${action}`)
      await loadInvoices()
      const actionLabel = { issue: 'issued', send: 'queued for email delivery',
        publish: 'published to the client portal', 'record-delivery': 'marked as delivered manually' }[action]
      setMessage(`Invoice ${invoice.invoiceNumber} was ${actionLabel}.`)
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

  const voidInvoice = async () => {
    if (!voiding) return
    setError('')
    setIsLoading(true)
    try {
      await api.delete(`/invoices/${voiding.id}`, { params: { reason: voidReason || undefined } })
      setVoiding(null)
      await loadInvoices()
      setMessage(voiding.status === 'DRAFT' ? 'Draft discarded.' : 'Invoice voided.')
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeading
        title="Invoices"
        subtitle="Review balances, send invoices, and download PDFs."
        action={<div className="flex gap-2">
          <Button variant="secondary" onClick={() => void loadInvoices()}>Refresh</Button>
          <Button onClick={() => navigate('/invoices/new')}>Create invoice</Button>
        </div>}
      />
      {error && <Feedback type="error" message={error} />}
      {message && <Feedback type="success" message={message} />}
      <div className="grid gap-4 sm:grid-cols-3">
        <MetricCard label="Open balance" value={money(metrics.outstanding, currency)} context="Visible invoices excluding drafts and cancellations" />
        <MetricCard label="Paid" value={money(metrics.paid, currency)} context="Paid invoices on this page" />
        <MetricCard label="Overdue" value={metrics.overdue} context="Past-due invoices on this page" />
      </div>
      <datalist id="invoice-status-options">{statuses.map((status) => <option key={status} value={status} />)}</datalist>
      <div className="flex items-end gap-3">
        <Input label="Search invoices" value={searchDraft} onChange={(event) => setSearchDraft(event.target.value)} />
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
          setSearch(searchDraft.trim())
          setPage(0)
        }}>Apply filter</Button>
        <Button type="button" variant="secondary" onClick={() => {
          setStatusDraft('')
          setStatusFilter('')
          setSearchDraft('')
          setSearch('')
          setPage(0)
          setError('')
        }}>Clear</Button>
      </div>
      {invoices.length === 0 ? (
        <EmptyState title="No invoices found" description="Create an invoice or change the status filter." action={<Button onClick={() => navigate('/invoices/new')}>Create invoice</Button>} />
      ) : (
        <DataTable headers={['Invoice', 'Client', 'Issued', 'Due', 'Status', 'Total', 'Amount due', 'Actions']}>
          {invoices.map((invoice) => (
            <tr key={invoice.id}>
              <td className="px-4 py-3 font-medium">{invoice.invoiceNumber}</td>
              <td className="px-4 py-3">{invoice.clientName}</td>
              <td className="px-4 py-3">{invoice.issueDate}</td>
              <td className="px-4 py-3">{invoice.dueDate}</td>
              <td className="px-4 py-3">
                <div className="flex flex-wrap gap-2">
                  <Badge status={badgeStatus(invoice.status)} label={invoice.status === 'SENT' ? 'ISSUED' : invoice.status} />
                  {invoice.overdue && invoice.status !== 'OVERDUE' && <Badge status="error" label="OVERDUE" />}
                  {invoice.deliveryStatus && <Badge status="neutral" label={invoice.deliveryStatus.replaceAll('_', ' ')} />}
                </div>
              </td>
              <td className="px-4 py-3">{money(invoice.grandTotal, invoice.currency ?? currency)}</td>
              <td className="px-4 py-3">{money(invoice.amountDue, invoice.currency ?? currency)}</td>
              <td className="px-4 py-3">
                <div className="flex flex-wrap gap-2">
                  <Button variant="secondary" onClick={() => setSelectedInvoice(invoice)}>View</Button>
                  {invoice.status === 'DRAFT' && (
                    <Button variant="invite" isLoading={isLoading} onClick={() => void invoiceAction(invoice, 'issue')}>Issue</Button>
                  )}
                  {invoice.status === 'DRAFT' && (
                    <Button variant="secondary" onClick={() => navigate(`/invoices/${invoice.id}/edit`)}>Edit</Button>
                  )}
                  {invoice.status !== 'DRAFT' && invoice.status !== 'CANCELLED' && (
                    <>
                      <Button variant="invite" isLoading={isLoading} onClick={() => void invoiceAction(invoice, 'send')}>Queue email</Button>
                      <Button variant="secondary" isLoading={isLoading} onClick={() => void invoiceAction(invoice, 'record-delivery')}>Record delivery</Button>
                    </>
                  )}
                  {invoice.status !== 'DRAFT' && invoice.status !== 'CANCELLED' && !invoice.published && (
                    <Button variant="secondary" isLoading={isLoading} onClick={() => void invoiceAction(invoice, 'publish')}>Publish to portal</Button>
                  )}
                  <Button variant="secondary" onClick={() => void downloadPdf(invoice)}>PDF</Button>
                  {invoice.status !== 'CANCELLED' && Number(invoice.amountPaid) === 0 && (
                    <Button variant="secondary" onClick={() => { setVoidReason(''); setVoiding(invoice) }}>
                      {invoice.status === 'DRAFT' ? 'Discard' : 'Void'}
                    </Button>
                  )}
                </div>
              </td>
            </tr>
          ))}
        </DataTable>
      )}
      {totalElements > 0 && <div className="flex items-center justify-between gap-3 text-sm">
        <span>Page {page + 1} of {totalPages} · {totalElements} invoices</span>
        <div className="flex gap-2">
          <Button variant="secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</Button>
          <Button variant="secondary" disabled={page + 1 >= totalPages} onClick={() => setPage(page + 1)}>Next</Button>
        </div>
      </div>}
      <Dialog open={voiding !== null} onOpenChange={(open) => { if (!open) setVoiding(null) }}
        title={voiding?.status === 'DRAFT' ? 'Discard draft' : 'Void invoice'}>
        <form className="space-y-4" onSubmit={(event) => { event.preventDefault(); void voidInvoice() }}>
          {voiding?.status !== 'DRAFT' && <Input label="Reason for voiding" required maxLength={500}
            value={voidReason} onChange={(event) => setVoidReason(event.target.value)} />}
          {error && <Feedback type="error" message={error} />}
          <Button type="submit" variant="destructive" isLoading={isLoading}>{voiding?.status === 'DRAFT' ? 'Discard draft' : 'Void invoice'}</Button>
        </form>
      </Dialog>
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
