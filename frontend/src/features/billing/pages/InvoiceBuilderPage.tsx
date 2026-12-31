/**
 * Invoice Builder Page component/module.
 * Props are declared by the component types in this module.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useEffect, useMemo, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { Button, Callout, Feedback, Input, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, clientIdFromOption, clientOption, money } from '../utils'
import { LineItemsEditor } from '../components/LineItemsEditor'
import { emptyDraftLine, type CatalogItem, type DraftLine } from '../components/lineItems'
import { DuplicateWarningModal } from '../components/DuplicateWarningModal'

interface Client {
  id: number
  name: string
  email: string | null
}

interface Discount {
  id: number
  name: string
  type: 'FLAT' | 'PERCENTAGE' | 'QUANTITY' | 'EARLY_PAYMENT'
  value: number
  minAmount: number | null
  minQuantity: number | null
  active: boolean
}

interface Tax {
  id: number
  name: string
  rate: number
  isDefault: boolean
}

interface Recommendation {
  clientId: number
  recommendedDiscount: Discount | null
  recommendedDiscountAmount: number
  recommendedItems: Array<{ name: string; recommendedPrice: number; reason: string }>
}

interface InvoiceResponse {
  id: number | null
  invoiceNumber: string
  duplicateWarning: boolean
  matchingInvoiceNumber: string | null
}

const roundMoney = (value: number) => Math.round((value + Number.EPSILON) * 100) / 100

export function InvoiceBuilderPage({ invoiceId }: { invoiceId?: number }) {
  const { user } = useAuth()
  const navigate = useNavigate()
  const currency = user?.currency ?? 'USD'
  const [clients, setClients] = useState<Client[]>([])
  const [catalog, setCatalog] = useState<CatalogItem[]>([])
  const [discounts, setDiscounts] = useState<Discount[]>([])
  const [taxes, setTaxes] = useState<Tax[]>([])
  const [selectedClient, setSelectedClient] = useState('')
  const [clientId, setClientId] = useState<number | null>(null)
  const [issueDate, setIssueDate] = useState(new Date().toISOString().slice(0, 10))
  const [dueDate, setDueDate] = useState(() => {
    const date = new Date()
    date.setDate(date.getDate() + 30)
    return date.toISOString().slice(0, 10)
  })
  const [discountId, setDiscountId] = useState('')
  const [taxId, setTaxId] = useState('')
  const [notes, setNotes] = useState('')
  const [lines, setLines] = useState<DraftLine[]>([emptyDraftLine()])
  const [recommendation, setRecommendation] = useState<Recommendation | null>(null)
  const [duplicate, setDuplicate] = useState('')
  const [duplicateDialogOpen, setDuplicateDialogOpen] = useState(false)
  const [error, setError] = useState('')
  const [isLoading, setIsLoading] = useState(false)
  const [draftLoaded, setDraftLoaded] = useState(!invoiceId)

  useEffect(() => {
    Promise.all([
      api.get<Client[]>('/clients'),
      api.get<CatalogItem[]>('/pricing/items'),
      api.get<Discount[]>('/pricing/discounts'),
      api.get<Tax[]>('/pricing/taxes'),
      invoiceId ? api.get<{
        status: string; clientId: number; clientName: string; issueDate: string; dueDate: string; notes: string | null
        selectedTaxId: number | null; selectedDiscountId: number | null
        items: Array<{ pricingItemId: number | null; description: string; quantity: number; unitPrice: number }>
      }>(`/invoices/${invoiceId}`) : Promise.resolve(null),
    ])
      .then(([clientResponse, itemResponse, discountResponse, taxResponse, invoiceResponse]) => {
        setClients(clientResponse.data)
        setCatalog(itemResponse.data)
        setDiscounts(discountResponse.data)
        setTaxes(taxResponse.data)
        if (invoiceResponse) {
          const invoice = invoiceResponse.data
          if (invoice.status !== 'DRAFT') {
            setError('Only draft invoices can be edited.')
            return
          }
          setClientId(invoice.clientId)
          setSelectedClient(clientOption(invoice.clientName, invoice.clientId))
          setIssueDate(invoice.issueDate)
          setDueDate(invoice.dueDate)
          setDiscountId(String(invoice.selectedDiscountId ?? ''))
          setTaxId(String(invoice.selectedTaxId ?? ''))
          setNotes(invoice.notes ?? '')
          setLines(invoice.items.map((item) => ({
            ...item, key: crypto.randomUUID(),
            catalogItemName: itemResponse.data.find((entry) => entry.id === item.pricingItemId)?.name ?? '',
          })))
          setDraftLoaded(true)
        }
      })
      .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
  }, [invoiceId])

  useEffect(() => {
    if (!clientId) return
    api.get<Recommendation>(`/pricing/recommendations/${clientId}`)
      .then(({ data }) => setRecommendation(data))
      .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
  }, [clientId])

  const subtotal = useMemo(() => roundMoney(
    lines.reduce((total, line) => total + Math.max(0, line.unitPrice) * Math.max(1, line.quantity), 0),
  ), [lines])
  const quantity = useMemo(() => lines.reduce((total, line) => total + line.quantity, 0), [lines])
  const selectedDiscount = discounts.find((discount) => discount.id === Number(discountId) && discount.active)
  const discountTotal = useMemo(() => {
    if (!selectedDiscount || (selectedDiscount.minAmount !== null && subtotal < selectedDiscount.minAmount)) return 0
    switch (selectedDiscount.type) {
      case 'FLAT':
        return roundMoney(Math.min(subtotal, selectedDiscount.value))
      case 'PERCENTAGE':
        return roundMoney(subtotal * selectedDiscount.value / 100)
      case 'QUANTITY':
        return selectedDiscount.minQuantity !== null && quantity >= selectedDiscount.minQuantity
          ? roundMoney(subtotal * selectedDiscount.value / 100)
          : 0
      case 'EARLY_PAYMENT':
        return 0
    }
  }, [selectedDiscount, subtotal, quantity])
  const selectedTax = taxes.find((tax) => tax.id === Number(taxId)) ?? taxes.find((tax) => tax.isDefault)
  const taxable = Math.max(0, subtotal - discountTotal)
  const taxTotal = roundMoney(taxable * (selectedTax?.rate ?? 0) / 100)
  const grandTotal = roundMoney(taxable + taxTotal)

  const submit = async (event?: FormEvent<HTMLFormElement>, overrideDuplicate = false) => {
    event?.preventDefault()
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
        dueDate,
        discountId: discountId ? Number(discountId) : null,
        taxId: taxId ? Number(taxId) : null,
        notes,
        overrideDuplicate,
        items: lines.map(({ pricingItemId, description, quantity: lineQuantity, unitPrice }) => ({
          pricingItemId, description, quantity: lineQuantity, unitPrice,
        })),
      }
      const { data } = invoiceId
        ? await api.put<InvoiceResponse>(`/invoices/${invoiceId}`, payload)
        : await api.post<InvoiceResponse>('/invoices', payload)
      if (data.duplicateWarning) {
        setDuplicate(data.matchingInvoiceNumber ?? 'an existing invoice')
        setDuplicateDialogOpen(true)
      } else {
        navigate('/invoices')
      }
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const createAnyway = () => {
    setDuplicateDialogOpen(false)
    void submit(undefined, true)
  }

  const updateClient = (value: string) => {
    setSelectedClient(value)
    setClientId(clientIdFromOption(value))
  }

  return (
    <div className="space-y-6">
      <SectionHeading
        title={invoiceId ? 'Edit invoice draft' : 'Create invoice'}
        subtitle="Catalog prices, discounts, taxes, and totals are verified by the server."
        action={<Button variant="secondary" onClick={() => navigate('/invoices')}>Back to invoices</Button>}
      />
      {error && <Feedback type="error" message={error} />}
      <form className="space-y-6" onSubmit={(event) => void submit(event)}>
        <section className="grid gap-4 rounded-card border border-border bg-surface p-5 md:grid-cols-2">
          <datalist id="invoice-clients">
            {clients.map((client) => <option key={client.id} value={clientOption(client.name, client.id)} label={client.email ?? ''} />)}
          </datalist>
          <datalist id="invoice-discounts">
            {discounts.filter((discount) => discount.active).map((discount) => <option key={discount.id} value={discount.id} label={`${discount.name} — ${discount.type}`} />)}
          </datalist>
          <datalist id="invoice-taxes">
            {taxes.map((tax) => <option key={tax.id} value={tax.id} label={`${tax.name} (${tax.rate}%)`} />)}
          </datalist>
          <Input label="Client" list="invoice-clients" required value={selectedClient} onChange={(event) => updateClient(event.target.value)} />
          <Input label="Issue date" type="date" required value={issueDate} onChange={(event) => setIssueDate(event.target.value)} />
          <Input label="Due date" type="date" required value={dueDate} onChange={(event) => setDueDate(event.target.value)} />
          <Input label="Discount rule ID (optional)" type="number" min={1} list="invoice-discounts" value={discountId} onChange={(event) => setDiscountId(event.target.value)} />
          <Input label="Tax rule ID (blank uses default)" type="number" min={1} list="invoice-taxes" value={taxId} onChange={(event) => setTaxId(event.target.value)} />
        </section>

        {recommendation && recommendation.clientId === clientId && (
          <Callout title="Smart pricing recommendation" variant="info">
            <div className="space-y-2">
              {recommendation.recommendedDiscount
                ? <p>Suggested rule: <strong>{recommendation.recommendedDiscount.name}</strong> ({money(recommendation.recommendedDiscountAmount, currency)} estimated savings).</p>
                : <p>No discount rule currently qualifies for this client.</p>}
              {recommendation.recommendedItems.slice(0, 3).map((item) => (
                <p key={item.name}>{item.name}: {money(item.recommendedPrice, currency)} — {item.reason}</p>
              ))}
            </div>
          </Callout>
        )}

        <section className="space-y-4 rounded-card border border-border bg-surface p-5">
          <h2 className="text-base font-semibold text-text">Line items</h2>
          <LineItemsEditor items={catalog} lines={lines} onChange={setLines} />
        </section>

        <Input label="Invoice notes" value={notes} onChange={(event) => setNotes(event.target.value)} />

        <section className="ml-auto max-w-md space-y-2 rounded-card border border-border bg-surface p-5 text-sm">
          <p className="flex justify-between"><span>Subtotal</span><strong>{money(subtotal, currency)}</strong></p>
          <p className="flex justify-between"><span>Discount</span><strong>-{money(discountTotal, currency)}</strong></p>
          <p className="flex justify-between"><span>{selectedTax?.name ?? 'Tax'}</span><strong>{money(taxTotal, currency)}</strong></p>
          <p className="flex justify-between border-t border-border pt-3 text-base"><span>Grand total</span><strong>{money(grandTotal, currency)}</strong></p>
        </section>
        <Button type="submit" isLoading={isLoading} disabled={!draftLoaded} className="w-full md:w-auto">{invoiceId ? 'Save draft' : 'Create invoice'}</Button>
      </form>

      <DuplicateWarningModal
        open={duplicateDialogOpen}
        onOpenChange={setDuplicateDialogOpen}
        matchingInvoiceNumber={duplicate}
        isLoading={isLoading}
        error={error}
        onOverride={createAnyway}
      />
    </div>
  )
}
