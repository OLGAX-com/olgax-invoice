export interface CatalogItem {
  id: number
  name: string
  description: string | null
  basePrice: number
  unit: string | null
  active: boolean
}

export interface DraftLine {
  key: string
  pricingItemId: number | null
  catalogItemName: string
  description: string
  quantity: number
  unitPrice: number
}

export function emptyDraftLine(): DraftLine {
  return {
    key: crypto.randomUUID(),
    pricingItemId: null,
    catalogItemName: '',
    description: '',
    quantity: 1,
    unitPrice: 0,
  }
}
