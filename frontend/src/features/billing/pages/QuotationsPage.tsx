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
  const [applyEarlyPaymentDiscount, setApplyEarlyPaymentDiscount] = useState(false)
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

  const openNew = () => {
    setSelectedClient('')
    setClientId(null)
    setIssueDate(new Date().toISOString().slice(0, 10))
    setValidUntil('')
    setDiscountId('')
    setTaxId('')
    setApplyEarlyPaymentDiscount(false)
    setNotes('')
    setLines(initialLines())
    setError('')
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
      await api.post('/quotations', {
        clientId,
        issueDate,
        validUntil: validUntil || null,
        discountId: discountId ? Number(discountId) : null,
        taxId: taxId ? Number(taxId) : null,
        applyEarlyPaymentDiscount,
        notes,
        items: lines.map(({ pricingItemId, description, quantity, unitPrice }) => ({
          pricingItemId, description, quantity, unitPrice,
        })),
      })
      setDialogOpen(false)
      await loadData()
      setMessage('Quotation created.')
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setIsLoading(false)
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
              <td className="px-4 py-3">{money(quotation.grandTotal, currency)}</td>
              <td className="px-4 py-3">
                {quotation.status !== 'CONVERTED' && <Button variant="secondary" isLoading={isLoading} onClick={() => void convertQuotation(quotation.id)}>Convert to invoice</Button>}
              </td>
            </tr>
          ))}
        </DataTable>
      )}
      <Dialog open={dialogOpen} onOpenChange={setDialogOpen} title="Create quotation" description="Items are priced on the server from your organization catalog.">
        <form className="max-h-[75vh] space-y-4 overflow-y-auto pr-1" onSubmit={submitQuotation}>
          <datalist id="quotation-clients">
            {clients.map((client) => <option key={client.id} value={clientOption(client.name, client.id)} label={client.email ?? ''} />)}
          </datalist>
          <datalist id="quotation-discounts">
            {discounts.filter((discount) => discount.active).map((discount) => <option key={discount.id} value={discount.id} label={discount.name} />)}
          </datalist>
          <datalist id="quotation-taxes">
            {taxes.map((tax) => <option key={tax.id} value={tax.id} label={`${tax.name} (${tax.rate}%)`} />)}
          </datalist>
          <Input label="Client" list="quotation-clients" required value={selectedClient} onChange={(event) => updateClient(event.target.value)} />
          <div className="grid gap-3 sm:grid-cols-2">
            <Input label="Issue date" type="date" required value={issueDate} onChange={(event) => setIssueDate(event.target.value)} />
            <Input label="Valid until" type="date" value={validUntil} onChange={(event) => setValidUntil(event.target.value)} />
            <Input label="Discount rule ID (optional)" type="number" min={1} list="quotation-discounts" value={discountId} onChange={(event) => setDiscountId(event.target.value)} />
            <Input label="Tax rule ID (blank uses default)" type="number" min={1} list="quotation-taxes" value={taxId} onChange={(event) => setTaxId(event.target.value)} />
          </div>
          <Input label="Apply early-payment incentive" type="checkbox" className="!h-4 !w-4 accent-primary" checked={applyEarlyPaymentDiscount} onChange={(event) => setApplyEarlyPaymentDiscount(event.target.checked)} />
          <LineItemsEditor items={catalog} lines={lines} onChange={setLines} />
          <Input label="Notes" value={notes} onChange={(event) => setNotes(event.target.value)} />
          {error && <Feedback type="error" message={error} />}
          <Button type="submit" className="w-full" isLoading={isLoading}>Save quotation</Button>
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
