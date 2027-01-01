/** Describes an item available in the billing pricing catalog. */
export interface CatalogItem {
  id: number
  name: string
  description: string | null
  basePrice: number
  unit: string | null
  active: boolean
}

/** Represents one editable invoice or quotation line. */
export interface DraftLine {
  key: string
  pricingItemId: number | null
  catalogItemName: string
  description: string
  quantity: number
  unitPrice: number
}

/** Creates an empty line with a unique key and default values. */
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
