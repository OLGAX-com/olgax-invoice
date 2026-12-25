/**
 * Line Items Editor component/module.
 * Props are declared by the component types in this module.
 * API integration: no direct HTTP calls are made in this module.
 */
import { useId } from 'react'
import { Button, Input } from '../../../components/ui'
import { emptyDraftLine, type CatalogItem, type DraftLine } from './lineItems'

interface LineItemsEditorProps {
  items: CatalogItem[]
  lines: DraftLine[]
  onChange: (lines: DraftLine[]) => void
}

export function LineItemsEditor({ items, lines, onChange }: LineItemsEditorProps) {
  const listId = `catalog-items-${useId().replaceAll(':', '')}`

  const updateLine = (index: number, patch: Partial<DraftLine>) => {
    onChange(lines.map((line, lineIndex) => lineIndex === index ? { ...line, ...patch } : line))
  }

  const selectItem = (index: number, value: string) => {
    const item = items.find((catalogItem) => catalogItem.name.toLowerCase() === value.trim().toLowerCase())
    if (item) {
      updateLine(index, {
        catalogItemName: item.name,
        pricingItemId: item.id,
        description: item.name,
        unitPrice: item.basePrice,
      })
    } else {
      updateLine(index, {
        catalogItemName: value,
        pricingItemId: null,
        description: value,
      })
    }
  }

  return (
    <div className="space-y-4">
      <datalist id={listId}>
        {items.filter((item) => item.active).map((item) => (
          <option key={item.id} value={item.name} label={`${item.basePrice.toFixed(2)} ${item.unit ?? ''}`} />
        ))}
      </datalist>
      {lines.map((line, index) => (
        <div key={line.key} className="rounded-input border border-border p-3">
          <div className="mb-2 flex items-center justify-between gap-3">
            <span className="text-sm font-medium text-text">Line item #{index + 1}</span>
            <Button
              type="button"
              variant="destructive"
              className="h-9 shrink-0 px-3"
              disabled={lines.length === 1}
              aria-label={`Remove line ${index + 1}`}
              onClick={() => onChange(lines.filter((_, lineIndex) => lineIndex !== index))}
            >
              Remove
            </Button>
          </div>
          <div className="grid grid-cols-1 gap-3 items-end md:grid-cols-12">
            <div className="md:col-span-4">
              <Input
                label="Catalog item"
                list={listId}
                value={line.catalogItemName}
                onChange={(event) => selectItem(index, event.target.value)}
                placeholder="Choose an item or enter a custom description"
              />
            </div>
            <div className="md:col-span-4">
              <Input
                label="Description"
                required
                value={line.description}
                onChange={(event) => updateLine(index, { description: event.target.value })}
              />
            </div>
            <div className="md:col-span-2">
              <Input
                label="Qty"
                type="number"
                min={1}
                required
                className="min-w-[64px]"
                value={line.quantity}
                onChange={(event) => updateLine(index, { quantity: Math.max(1, Number(event.target.value) || 1) })}
              />
            </div>
            <div className="md:col-span-2">
              <Input
                label="Unit price"
                labelClassName="whitespace-nowrap"
                type="number"
                min={0}
                step="0.01"
                required
                value={line.unitPrice}
                onChange={(event) => updateLine(index, { unitPrice: Math.max(0, Number(event.target.value) || 0) })}
              />
            </div>
          </div>
        </div>
      ))}
      <Button type="button" variant="secondary" onClick={() => onChange([...lines, emptyDraftLine()])}>
        Add line item
      </Button>
    </div>
  )
}
