/**
 * Pricing Catalog Page component/module.
 * Props are declared by the component types in this module.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useEffect, useState, type FormEvent } from 'react'
import { Badge, Button, DataTable, EmptyState, Feedback, Input, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../utils'

interface PricingItem {
  id: number
  name: string
  description: string | null
  basePrice: number
  unit: string | null
  active: boolean
}

interface Discount {
  id: number
  name: string
  type: 'FLAT' | 'PERCENTAGE' | 'QUANTITY' | 'EARLY_PAYMENT'
  value: number
  minAmount: number | null
  minQuantity: number | null
  validFrom: string | null
  validTo: string | null
  active: boolean
}

interface Tax {
  id: number
  name: string
  rate: number
  isDefault: boolean
}

type CatalogTab = 'items' | 'discounts' | 'taxes'

const blankItem = { name: '', description: '', basePrice: 0, unit: '', active: true }
const blankDiscount = {
  name: '', type: 'PERCENTAGE', value: 0, minAmount: '', minQuantity: '',
  validFrom: '', validTo: '', active: true,
}
const blankTax = { name: '', rate: 0, isDefault: false }

export function PricingCatalogPage() {
  const { user } = useAuth()
  const currency = user?.currency ?? 'USD'
  const [tab, setTab] = useState<CatalogTab>('items')
  const [items, setItems] = useState<PricingItem[]>([])
  const [discounts, setDiscounts] = useState<Discount[]>([])
  const [taxes, setTaxes] = useState<Tax[]>([])
  const [itemForm, setItemForm] = useState(blankItem)
  const [discountForm, setDiscountForm] = useState(blankDiscount)
  const [taxForm, setTaxForm] = useState(blankTax)
  const [editingItemId, setEditingItemId] = useState<number | null>(null)
  const [editingDiscountId, setEditingDiscountId] = useState<number | null>(null)
  const [editingTaxId, setEditingTaxId] = useState<number | null>(null)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [isLoading, setIsLoading] = useState(false)

  const loadCatalog = async () => {
    const [itemResponse, discountResponse, taxResponse] = await Promise.all([
      api.get<PricingItem[]>('/pricing/items'),
      api.get<Discount[]>('/pricing/discounts'),
      api.get<Tax[]>('/pricing/taxes'),
    ])
    setItems(itemResponse.data)
    setDiscounts(discountResponse.data)
    setTaxes(taxResponse.data)
  }

  useEffect(() => {
    Promise.all([
      api.get<PricingItem[]>('/pricing/items'),
      api.get<Discount[]>('/pricing/discounts'),
      api.get<Tax[]>('/pricing/taxes'),
    ])
      .then(([itemResponse, discountResponse, taxResponse]) => {
        setItems(itemResponse.data)
        setDiscounts(discountResponse.data)
        setTaxes(taxResponse.data)
      })
      .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
  }, [])

  const saveItem = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setIsLoading(true)
    setError('')
    setMessage('')
    try {
      if (editingItemId) await api.put(`/pricing/items/${editingItemId}`, { ...itemForm, id: editingItemId })
      else await api.post('/pricing/items', itemForm)
      setEditingItemId(null)
      setItemForm(blankItem)
      await loadCatalog()
      setMessage('Catalog item saved.')
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const archiveItem = async (item: PricingItem) => {
    setError('')
    try {
      await api.delete(`/pricing/items/${item.id}`)
      await loadCatalog()
      setMessage(`${item.name} was archived.`)
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    }
  }

  const saveDiscount = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setIsLoading(true)
    setError('')
    setMessage('')
    try {
      const payload = {
        ...discountForm,
        type: discountForm.type.toUpperCase(),
        minAmount: discountForm.minAmount === '' ? null : Number(discountForm.minAmount),
        minQuantity: discountForm.minQuantity === '' ? null : Number(discountForm.minQuantity),
        validFrom: discountForm.validFrom || null,
        validTo: discountForm.validTo || null,
      }
      if (editingDiscountId) await api.put(`/pricing/discounts/${editingDiscountId}`, { ...payload, id: editingDiscountId })
      else await api.post('/pricing/discounts', payload)
      setEditingDiscountId(null)
      setDiscountForm(blankDiscount)
      await loadCatalog()
      setMessage('Discount rule saved.')
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const archiveDiscount = async (discount: Discount) => {
    setError('')
    try {
      await api.delete(`/pricing/discounts/${discount.id}`)
      await loadCatalog()
      setMessage(`${discount.name} was archived.`)
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    }
  }

  const saveTax = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setIsLoading(true)
    setError('')
    setMessage('')
    try {
      if (editingTaxId) await api.put(`/pricing/taxes/${editingTaxId}`, { ...taxForm, id: editingTaxId })
      else await api.post('/pricing/taxes', taxForm)
      setEditingTaxId(null)
      setTaxForm(blankTax)
      await loadCatalog()
      setMessage('Tax rule saved.')
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const deleteTax = async (tax: Tax) => {
    setError('')
    try {
      await api.delete(`/pricing/taxes/${tax.id}`)
      await loadCatalog()
      setMessage(`${tax.name} was deleted.`)
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeading title="Pricing catalog" subtitle="Maintain products, services, discounts, and organization tax rates." />
      {error && <Feedback type="error" message={error} />}
      {message && <Feedback type="success" message={message} />}
      <div className="flex flex-wrap gap-2">
        <Button variant={tab === 'items' ? 'primary' : 'secondary'} onClick={() => setTab('items')}>Items</Button>
        <Button variant={tab === 'discounts' ? 'primary' : 'secondary'} onClick={() => setTab('discounts')}>Discount rules</Button>
        <Button variant={tab === 'taxes' ? 'primary' : 'secondary'} onClick={() => setTab('taxes')}>Taxes</Button>
      </div>

      {tab === 'items' && (
        <section className="space-y-4">
          <form className="grid gap-3 rounded-card border border-border bg-surface p-5 md:grid-cols-5" onSubmit={saveItem}>
            <Input label="Name" required value={itemForm.name} onChange={(event) => setItemForm({ ...itemForm, name: event.target.value })} />
            <Input label="Description" value={itemForm.description} onChange={(event) => setItemForm({ ...itemForm, description: event.target.value })} />
            <Input label="Base price" type="number" min={0} step="0.01" required value={itemForm.basePrice} onChange={(event) => setItemForm({ ...itemForm, basePrice: Number(event.target.value) || 0 })} />
            <Input label="Unit" value={itemForm.unit} onChange={(event) => setItemForm({ ...itemForm, unit: event.target.value })} />
            <div className="flex items-end gap-2">
              <Button type="submit" isLoading={isLoading}>{editingItemId ? 'Save item' : 'Add item'}</Button>
              {editingItemId && <Button type="button" variant="secondary" onClick={() => { setEditingItemId(null); setItemForm(blankItem) }}>Cancel</Button>}
            </div>
          </form>
          {items.length === 0 ? <EmptyState title="Catalog is empty" description="Add a service or product to reuse it on quotations and invoices." /> : (
            <DataTable headers={['Name', 'Description', 'Base price', 'Unit', 'Status', 'Actions']}>
              {items.map((item) => (
                <tr key={item.id}>
                  <td className="px-4 py-3 font-medium">{item.name}</td>
                  <td className="px-4 py-3">{item.description ?? '—'}</td>
                  <td className="px-4 py-3">{money(item.basePrice, currency)}</td>
                  <td className="px-4 py-3">{item.unit ?? '—'}</td>
                  <td className="px-4 py-3"><Badge status={item.active ? 'success' : 'neutral'} label={item.active ? 'ACTIVE' : 'ARCHIVED'} /></td>
                  <td className="px-4 py-3">
                    <div className="flex gap-2">
                      <Button variant="secondary" onClick={() => {
                        setEditingItemId(item.id)
                        setItemForm({ name: item.name, description: item.description ?? '', basePrice: item.basePrice, unit: item.unit ?? '', active: item.active })
                      }}>Edit</Button>
                      {item.active && <Button variant="destructive" onClick={() => void archiveItem(item)}>Archive</Button>}
                    </div>
                  </td>
                </tr>
              ))}
            </DataTable>
          )}
        </section>
      )}

      {tab === 'discounts' && (
        <section className="space-y-4">
          <form className="grid gap-3 rounded-card border border-border bg-surface p-5 md:grid-cols-4" onSubmit={saveDiscount}>
            <Input label="Rule name" required value={discountForm.name} onChange={(event) => setDiscountForm({ ...discountForm, name: event.target.value })} />
            <Input label="Mode" required list="discount-types" value={discountForm.type} onChange={(event) => setDiscountForm({ ...discountForm, type: event.target.value.toUpperCase() })} />
            <datalist id="discount-types">
              {['FLAT', 'PERCENTAGE', 'QUANTITY', 'EARLY_PAYMENT'].map((type) => <option key={type} value={type} />)}
            </datalist>
            <Input label="Value (amount or %)" type="number" min={0} step="0.01" required value={discountForm.value} onChange={(event) => setDiscountForm({ ...discountForm, value: Number(event.target.value) || 0 })} />
            <Input label="Minimum amount" type="number" min={0} step="0.01" value={discountForm.minAmount} onChange={(event) => setDiscountForm({ ...discountForm, minAmount: event.target.value })} />
            <Input label="Minimum quantity" type="number" min={1} value={discountForm.minQuantity} onChange={(event) => setDiscountForm({ ...discountForm, minQuantity: event.target.value })} />
            <Input label="Valid from" type="date" value={discountForm.validFrom} onChange={(event) => setDiscountForm({ ...discountForm, validFrom: event.target.value })} />
            <Input label="Valid through" type="date" value={discountForm.validTo} onChange={(event) => setDiscountForm({ ...discountForm, validTo: event.target.value })} />
            <div className="flex items-end gap-2 md:col-span-4">
              <Button type="submit" isLoading={isLoading}>{editingDiscountId ? 'Save rule' : 'Add rule'}</Button>
              {editingDiscountId && <Button type="button" variant="secondary" onClick={() => { setEditingDiscountId(null); setDiscountForm(blankDiscount) }}>Cancel</Button>}
            </div>
          </form>
          {discounts.length === 0 ? <EmptyState title="No discount rules" description="Create flat, percentage, quantity, or early-payment rules." /> : (
            <DataTable headers={['Name', 'Mode', 'Value', 'Threshold', 'Valid dates', 'Status', 'Actions']}>
              {discounts.map((discount) => (
                <tr key={discount.id}>
                  <td className="px-4 py-3 font-medium">{discount.name}</td>
                  <td className="px-4 py-3">{discount.type}</td>
                  <td className="px-4 py-3">{discount.type === 'FLAT' ? money(discount.value, currency) : `${discount.value}%`}</td>
                  <td className="px-4 py-3">{discount.minQuantity ? `${discount.minQuantity} units` : discount.minAmount ? money(discount.minAmount, currency) : '—'}</td>
                  <td className="px-4 py-3">{discount.validFrom ?? 'Any'} – {discount.validTo ?? 'open'}</td>
                  <td className="px-4 py-3"><Badge status={discount.active ? 'success' : 'neutral'} label={discount.active ? 'ACTIVE' : 'INACTIVE'} /></td>
                  <td className="px-4 py-3">
                    <div className="flex gap-2">
                      <Button variant="secondary" onClick={() => {
                        setEditingDiscountId(discount.id)
                        setDiscountForm({
                          name: discount.name, type: discount.type, value: discount.value,
                          minAmount: discount.minAmount?.toString() ?? '', minQuantity: discount.minQuantity?.toString() ?? '',
                          validFrom: discount.validFrom ?? '', validTo: discount.validTo ?? '', active: discount.active,
                        })
                      }}>Edit</Button>
                      {discount.active && <Button variant="destructive" onClick={() => void archiveDiscount(discount)}>Archive</Button>}
                    </div>
                  </td>
                </tr>
              ))}
            </DataTable>
          )}
        </section>
      )}

      {tab === 'taxes' && (
        <section className="space-y-4">
          <form className="grid gap-3 rounded-card border border-border bg-surface p-5 md:grid-cols-4" onSubmit={saveTax}>
            <Input label="Tax name" required value={taxForm.name} onChange={(event) => setTaxForm({ ...taxForm, name: event.target.value })} />
            <Input label="Rate (%)" type="number" min={0} max={100} step="0.01" required value={taxForm.rate} onChange={(event) => setTaxForm({ ...taxForm, rate: Number(event.target.value) || 0 })} />
            <Input label="Default tax" type="checkbox" className="!h-4 !w-4 accent-primary" checked={taxForm.isDefault} onChange={(event) => setTaxForm({ ...taxForm, isDefault: event.target.checked })} />
            <div className="flex items-end gap-2">
              <Button type="submit" isLoading={isLoading}>{editingTaxId ? 'Save tax' : 'Add tax'}</Button>
              {editingTaxId && <Button type="button" variant="secondary" onClick={() => { setEditingTaxId(null); setTaxForm(blankTax) }}>Cancel</Button>}
            </div>
          </form>
          {taxes.length === 0 ? <EmptyState title="No tax rates" description="Add the tax rates used by your organization." /> : (
            <DataTable headers={['Tax', 'Rate', 'Default', 'Actions']}>
              {taxes.map((tax) => (
                <tr key={tax.id}>
                  <td className="px-4 py-3 font-medium">{tax.name}</td>
                  <td className="px-4 py-3">{tax.rate}%</td>
                  <td className="px-4 py-3">{tax.isDefault ? <Badge status="success" label="DEFAULT" /> : '—'}</td>
                  <td className="px-4 py-3">
                    <div className="flex gap-2">
                      <Button variant="secondary" onClick={() => { setEditingTaxId(tax.id); setTaxForm({ name: tax.name, rate: tax.rate, isDefault: tax.isDefault }) }}>Edit</Button>
                      <Button variant="destructive" onClick={() => void deleteTax(tax)}>Delete</Button>
                    </div>
                  </td>
                </tr>
              ))}
            </DataTable>
          )}
        </section>
      )}
    </div>
  )
}
