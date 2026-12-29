/**
 * Quotations Page component/module.
 * Props are declared by the component types in this module.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useEffect, useState, type FormEvent } from 'react'
import { Badge, Button, DataTable, Dialog, EmptyState, Feedback, Input, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, clientIdFromOption, clientOption, money } from '../utils'
import { LineItemsEditor } from '../components/LineItemsEditor'
import { emptyDraftLine, type CatalogItem, type DraftLine } from '../components/lineItems'

interface Client {
  id: number
  name: string
  email: string | null
}

interface Discount {
  id: number
  name: string
  active: boolean
  type?: 'FLAT' | 'PERCENTAGE' | 'QUANTITY' | 'EARLY_PAYMENT'
  value?: number
}

interface Tax {
  id: number
  name: string
  rate: number
}

interface Quotation {
  id: number
  quotationNumber: string
  clientId: number
  clientName: string
  issueDate: string
  validUntil: string | null
  status: 'DRAFT' | 'SENT' | 'ACCEPTED' | 'REJECTED' | 'CONVERTED'
  grandTotal: number
  currency: string | null
  expired: boolean
  notes: string | null
  selectedDiscountId: number | null
  selectedTaxId: number | null
  items: Array<{ pricingItemId: number | null; description: string; quantity: number; unitPrice: number }>
}

interface InvoiceResponse {
  id: number | null
  invoiceNumber: string
  duplicateWarning: boolean
  matchingInvoiceNumber: string | null
}

const initialLines = () => [emptyDraftLine()]

export function QuotationsPage() {
  const { user } = useAuth()
  const currency = user?.currency ?? 'USD'
  const [quotations, setQuotations] = useState<Quotation[]>([])
  const [clients, setClients] = useState<Client[]>([])
  const [catalog, setCatalog] = useState<CatalogItem[]>([])
  const [discounts, setDiscounts] = useState<Discount[]>([])
  const [taxes, setTaxes] = useState<Tax[]>([])
  const [dialogOpen, setDialogOpen] = useState(false)
  const [selectedClient, setSelectedClient] = useState('')
  const [clientId, setClientId] = useState<number | null>(null)
  const [issueDate, setIssueDate] = useState(new Date().toISOString().slice(0, 10))
  const [validUntil, setValidUntil] = useState('')
  const [discountId, setDiscountId] = useState('')
  const [taxId, setTaxId] = useState('')
  const [editingId, setEditingId] = useState<number | null>(null)
  const [accepting, setAccepting] = useState<Quotation | null>(null)
  const [evidence, setEvidence] = useState('')
  const [notes, setNotes] = useState('')
  const [lines, setLines] = useState<DraftLine[]>(initialLines)
  const [pendingDuplicate, setPendingDuplicate] = useState<{ quotationId: number; invoiceNumber: string } | null>(null)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [isLoading, setIsLoading] = useState(false)

  const loadData = async () => {
    const [quotationResponse, clientResponse, itemResponse, discountResponse, taxResponse] = await Promise.all([
      api.get<Quotation[]>('/quotations'),
      api.get<Client[]>('/clients'),
      api.get<CatalogItem[]>('/pricing/items'),
      api.get<Discount[]>('/pricing/discounts'),
      api.get<Tax[]>('/pricing/taxes'),
    ])
    setQuotations(quotationResponse.data)
    setClients(clientResponse.data)
    setCatalog(itemResponse.data)
    setDiscounts(discountResponse.data)
    setTaxes(taxResponse.data)
  }

  useEffect(() => {
    Promise.all([
      api.get<Quotation[]>('/quotations'),
      api.get<Client[]>('/clients'),
      api.get<CatalogItem[]>('/pricing/items'),
      api.get<Discount[]>('/pricing/discounts'),
      api.get<Tax[]>('/pricing/taxes'),
    ])
      .then(([quotationResponse, clientResponse, itemResponse, discountResponse, taxResponse]) => {
        setQuotations(quotationResponse.data)
        setClients(clientResponse.data)
        setCatalog(itemResponse.data)
        setDiscounts(discountResponse.data)
        setTaxes(taxResponse.data)
      })
      .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
  }, [])

  useEffect(() => {
    const refresh = () => {
      void api.get<Quotation[]>('/quotations')
        .then(({ data }) => setQuotations(data))
        .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
    }
    const interval = window.setInterval(refresh, 15000)
    window.addEventListener('focus', refresh)
    return () => {
      window.clearInterval(interval)
      window.removeEventListener('focus', refresh)
    }
  }, [])

  const openNew = () => {
    setEditingId(null)
    setSelectedClient('')
    setClientId(null)
    setIssueDate(new Date().toISOString().slice(0, 10))
    setValidUntil('')
    setDiscountId('')
    setTaxId('')
    setNotes('')
    setLines(initialLines())
    setError('')
    setDialogOpen(true)
  }

  const openEdit = (quotation: Quotation) => {
    setEditingId(quotation.id)
    setSelectedClient(clientOption(quotation.clientName, quotation.clientId))
    setClientId(quotation.clientId)
    setIssueDate(quotation.issueDate)
    setValidUntil(quotation.validUntil ?? '')
    setDiscountId(String(quotation.selectedDiscountId ?? ''))
    setTaxId(String(quotation.selectedTaxId ?? ''))
    setNotes(quotation.notes ?? '')
    setLines(quotation.items.map((item) => ({
      ...item, key: crypto.randomUUID(), catalogItemName: catalog.find((entry) => entry.id === item.pricingItemId)?.name ?? '',
    })))
    setDialogOpen(true)
  }

  const submitQuotation = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (!clientId) {
      setError('Choose a client from the suggestions.')
      return
    }
    setError('')
    setIsLoading(true)
    try {
      const payload = {
        clientId,
        issueDate,
        validUntil: validUntil || null,
        discountId: discountId ? Number(discountId) : null,
        taxId: taxId ? Number(taxId) : null,
        notes,
        items: lines.map(({ pricingItemId, description, quantity, unitPrice }) => ({
          pricingItemId, description, quantity, unitPrice,
        })),
      }
      if (editingId) await api.put(`/quotations/${editingId}`, payload)
      else await api.post('/quotations', payload)
      setDialogOpen(false)
      await loadData()
      setMessage(editingId ? 'Quotation draft saved.' : 'Quotation created.')
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const changeStatus = async (quotation: Quotation, status: 'SENT' | 'ACCEPTED' | 'REJECTED') => {
    setError('')
    setIsLoading(true)
    try {
      const endpoint = status === 'SENT' ? 'send' : status === 'ACCEPTED' ? 'accept' : 'reject'
      await api.post(`/quotations/${quotation.id}/${endpoint}`, status === 'SENT'
        ? undefined
        : { status, evidence: status === 'ACCEPTED' ? evidence : null })
      setAccepting(null)
      setEvidence('')
      await loadData()
      setMessage(status === 'SENT' ? 'Sharing recorded.' : 'Client response recorded.')
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const downloadPdf = async (quotation: Quotation) => {
    try {
      const { data } = await api.get<Blob>(`/quotations/${quotation.id}/pdf`, { responseType: 'blob' })
      const url = URL.createObjectURL(data)
      const link = document.createElement('a')
      link.href = url
      link.download = `${quotation.quotationNumber}.pdf`
      link.click()
      URL.revokeObjectURL(url)
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    }
  }

  const convertQuotation = async (quotationId: number, overrideDuplicate = false) => {
    setError('')
    setIsLoading(true)
    try {
      const { data } = await api.post<InvoiceResponse>(
        `/quotations/${quotationId}/convert`,
        null,
        { params: { overrideDuplicate } },
      )
      if (data.duplicateWarning) {
        setPendingDuplicate({ quotationId, invoiceNumber: data.matchingInvoiceNumber ?? 'another invoice' })
      } else {
        setPendingDuplicate(null)
        setMessage(`Converted to invoice ${data.invoiceNumber}.`)
        await loadData()
      }
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const updateClient = (value: string) => {
    setSelectedClient(value)
    setClientId(clientIdFromOption(value))
  }

  return (
    <div className="space-y-6">
      <SectionHeading
        title="Quotations"
        subtitle="Prepare client quotes and convert accepted work into invoices."
        action={<Button onClick={openNew}>New quotation</Button>}
      />
      {error && <Feedback type="error" message={error} />}
      {message && <Feedback type="success" message={message} />}
      {quotations.length === 0 ? (
        <EmptyState title="No quotations" description="Create a quotation to share pricing with a client." action={<Button onClick={openNew}>New quotation</Button>} />
      ) : (
        <DataTable headers={['Quotation', 'Client', 'Issue date', 'Valid until', 'Status', 'Total', 'Action']}>
          {quotations.map((quotation) => (
            <tr key={quotation.id}>
              <td className="px-4 py-3 font-medium">{quotation.quotationNumber}</td>
              <td className="px-4 py-3">{quotation.clientName}</td>
              <td className="px-4 py-3">{quotation.issueDate}</td>
              <td className="px-4 py-3">{quotation.validUntil ?? '—'}</td>
              <td className="px-4 py-3"><Badge status={quotation.status === 'CONVERTED' ? 'success' : quotation.status === 'REJECTED' ? 'error' : 'neutral'} label={quotation.status} /></td>
              <td className="px-4 py-3">{money(quotation.grandTotal, quotation.currency ?? currency)}</td>
              <td className="px-4 py-3">
                <div className="flex flex-wrap gap-2">
                  <Button variant="secondary" onClick={() => void downloadPdf(quotation)}>PDF</Button>
                  {quotation.status === 'DRAFT' && <Button variant="secondary" onClick={() => openEdit(quotation)}>Edit</Button>}
                  {quotation.status === 'DRAFT' && !quotation.expired && (
                    <Button variant="secondary" isLoading={isLoading} onClick={() => void changeStatus(quotation, 'SENT')}>Record sharing</Button>
                  )}
                  {quotation.status === 'SENT' && !quotation.expired && <>
                    <Button variant="secondary" onClick={() => { setEvidence(''); setAccepting(quotation) }}>Record acceptance</Button>
                    <Button variant="secondary" isLoading={isLoading} onClick={() => void changeStatus(quotation, 'REJECTED')}>Record rejection</Button>
                  </>}
                  {quotation.status === 'ACCEPTED' && !quotation.expired && (
                    <Button variant="secondary" isLoading={isLoading} onClick={() => void convertQuotation(quotation.id)}>Convert to invoice</Button>
                  )}
                  {quotation.expired && ['DRAFT', 'SENT', 'ACCEPTED'].includes(quotation.status) && <Badge label="Expired" status="warning" />}
                </div>
              </td>
            </tr>
          ))}
        </DataTable>
      )}
      <Dialog open={dialogOpen} onOpenChange={setDialogOpen} title={editingId ? 'Edit quotation' : 'Create quotation'} description="Items are priced on the server from your organization catalog." className="max-w-3xl w-full">
        <form className="max-h-[75vh] space-y-4 overflow-x-hidden overflow-y-auto pr-1" onSubmit={submitQuotation}>
          <datalist id="quotation-clients">
            {clients.map((client) => <option key={client.id} value={clientOption(client.name, client.id)} label={client.email ?? ''} />)}
          </datalist>
          <Input label="Client" list="quotation-clients" required value={selectedClient} onChange={(event) => updateClient(event.target.value)} />
          <div className="grid gap-3 sm:grid-cols-2">
            <Input label="Issue date" type="date" required value={issueDate} onChange={(event) => setIssueDate(event.target.value)} />
            <Input label="Valid until" type="date" value={validUntil} onChange={(event) => setValidUntil(event.target.value)} />
            <div className="flex flex-col gap-1.5">
              <label className="text-sm font-medium text-text" htmlFor="quotation-discount">Discount rule (optional)</label>
              <select
                id="quotation-discount"
                value={discountId}
                onChange={(event) => setDiscountId(event.target.value)}
                className="h-[45px] w-full rounded-input border border-border bg-surface px-3.5 text-sm text-text"
              >
                <option value="">No discount</option>
                {discounts.filter((discount) => discount.active).map((discount) => (
                  <option key={discount.id} value={discount.id}>
                    {discount.name} — {discount.type === 'PERCENTAGE' ? `${discount.value ?? 0}%` : discount.type === 'FLAT' ? `${discount.value ?? 0} amount` : discount.type ?? 'discount'}
                  </option>
                ))}
              </select>
            </div>
            <div className="flex flex-col gap-1.5">
              <label className="text-sm font-medium text-text" htmlFor="quotation-tax">Tax rule (default)</label>
              <select
                id="quotation-tax"
                value={taxId}
                onChange={(event) => setTaxId(event.target.value)}
                className="h-[45px] w-full rounded-input border border-border bg-surface px-3.5 text-sm text-text"
              >
                <option value="">Default tax</option>
                {taxes.map((tax) => (
                  <option key={tax.id} value={tax.id}>{tax.name} — {tax.rate}%</option>
                ))}
              </select>
            </div>
          </div>
          <LineItemsEditor items={catalog} lines={lines} onChange={setLines} />
          <Input label="Notes" value={notes} onChange={(event) => setNotes(event.target.value)} />
          {error && <Feedback type="error" message={error} />}
          <Button type="submit" className="w-full" isLoading={isLoading}>Save quotation</Button>
        </form>
      </Dialog>
      <Dialog open={accepting !== null} onOpenChange={(open) => { if (!open) setAccepting(null) }} title="Record client acceptance">
        <form className="space-y-4" onSubmit={(event) => {
          event.preventDefault()
          if (accepting) void changeStatus(accepting, 'ACCEPTED')
        }}>
          <Input label="Accepted by and how" required maxLength={500} value={evidence} onChange={(event) => setEvidence(event.target.value)} />
          <Button type="submit" isLoading={isLoading}>Save acceptance</Button>
        </form>
      </Dialog>
      <Dialog
        open={pendingDuplicate !== null}
        onOpenChange={(open) => { if (!open) setPendingDuplicate(null) }}
        title="Possible duplicate invoice"
        description={`This quotation matches ${pendingDuplicate?.invoiceNumber ?? 'an existing invoice'} by client, total, and date.`}
      >
        <div className="space-y-4">
          <Feedback type="error" message="Review the existing invoice before continuing." />
          {error && <Feedback type="error" message={error} />}
          <div className="flex justify-end gap-3">
            <Button variant="secondary" onClick={() => setPendingDuplicate(null)}>Cancel</Button>
            <Button isLoading={isLoading} onClick={() => {
              if (pendingDuplicate) void convertQuotation(pendingDuplicate.quotationId, true)
            }}>Convert anyway</Button>
          </div>
        </div>
      </Dialog>
    </div>
  )
}
