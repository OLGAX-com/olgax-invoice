/**
 * Ocr Receipt Modal component/module.
 * Props are declared by the component types in this module.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react'
import { Badge, Button, Dialog, Feedback, Input } from '../../../components/ui'
import api from '../../../lib/axios'
import { billingErrorMessage } from '../../billing/utils'
import type { ExpensePayload, OcrExtraction } from '../types'

const categories = ['Travel', 'Utilities', 'Software', 'Office Supplies', 'Meals', 'General']

interface OcrReceiptModalProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  onSaved: () => void
}

export function OcrReceiptModal({ open, onOpenChange, onSaved }: OcrReceiptModalProps) {
  const [file, setFile] = useState<File | null>(null)
  const [extraction, setExtraction] = useState<OcrExtraction | null>(null)
  const [vendor, setVendor] = useState('')
  const [amount, setAmount] = useState('')
  const [expenseDate, setExpenseDate] = useState('')
  const [category, setCategory] = useState('General')
  const [notes, setNotes] = useState('')
  const [reviewed, setReviewed] = useState(false)
  const [isExtracting, setIsExtracting] = useState(false)
  const [isSaving, setIsSaving] = useState(false)
  const [error, setError] = useState('')
  const operationId = useRef(0)
  const previewUrl = useMemo(() => file ? URL.createObjectURL(file) : '', [file])

  useEffect(() => () => {
    if (previewUrl) URL.revokeObjectURL(previewUrl)
  }, [previewUrl])

  const reset = () => {
    operationId.current += 1
    setFile(null)
    setExtraction(null)
    setVendor('')
    setAmount('')
    setExpenseDate('')
    setCategory('General')
    setNotes('')
    setReviewed(false)
    setIsExtracting(false)
    setIsSaving(false)
    setError('')
  }

  const close = (nextOpen: boolean) => {
    if (!nextOpen) {
      if (isSaving) return
      reset()
    }
    onOpenChange(nextOpen)
  }

  const upload = async () => {
    if (!file) {
      setError('Choose a PNG or JPEG receipt image first.')
      return
    }
    setError('')
    const currentOperation = ++operationId.current
    const selectedFile = file
    setIsExtracting(true)
    try {
      const body = new FormData()
      body.append('file', selectedFile)
      const { data } = await api.post<OcrExtraction>('/expenses/upload-ocr', body)
      if (currentOperation !== operationId.current) return
      setExtraction(data)
      setVendor(data.vendor ?? '')
      setAmount(data.amount === null ? '' : String(data.amount))
      setExpenseDate(data.expenseDate ?? '')
      setCategory(categories.includes(data.suggestedCategory) ? data.suggestedCategory : 'General')
      setReviewed(!data.requiresManualCheck)
    } catch (requestError) {
      if (currentOperation === operationId.current) setError(billingErrorMessage(requestError))
    } finally {
      if (currentOperation === operationId.current) setIsExtracting(false)
    }
  }

  const save = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (!extraction) {
      setError('Upload a receipt and review the extracted details before saving.')
      return
    }
    setError('')
    const currentOperation = ++operationId.current
    setIsSaving(true)
    const payload: ExpensePayload = {
      vendor: vendor.trim(),
      amount: Number(amount),
      expenseDate,
      category,
      receiptImageUrl: extraction.receiptImageUrl,
      ocrRawText: extraction.rawText || null,
      ocrConfidenceScore: extraction.confidenceScore,
      requiresManualCheck: extraction.requiresManualCheck,
      reviewed,
      notes: notes.trim() || null,
    }
    try {
      await api.post('/expenses', payload)
      if (currentOperation === operationId.current) {
        onSaved()
        reset()
        onOpenChange(false)
      }
    } catch (requestError) {
      if (currentOperation === operationId.current) setError(billingErrorMessage(requestError))
    } finally {
      if (currentOperation === operationId.current) setIsSaving(false)
    }
  }

  return (
    <Dialog
      open={open}
      onOpenChange={close}
      title="Upload receipt with OCR"
      description="Extract receipt details, verify the fields, then save the expense."
    >
      <form className="space-y-4" onSubmit={(event) => void save(event)}>
        {error && <Feedback type="error" message={error} />}
        <div className="grid gap-4 md:grid-cols-2">
          <div className="space-y-3">
            <Input
              label="Receipt image"
              type="file"
              accept="image/png,image/jpeg"
              disabled={isExtracting || isSaving}
              onChange={(event) => {
                operationId.current += 1
                setFile(event.target.files?.[0] ?? null)
                setExtraction(null)
                setError('')
              }}
            />
            {previewUrl
              ? <img src={previewUrl} alt="Selected receipt preview" className="max-h-72 w-full rounded-card border border-border object-contain" />
              : <div className="flex min-h-48 items-center justify-center rounded-card border border-dashed border-border bg-canvas text-sm text-muted">Receipt preview appears here</div>}
            <Button type="button" variant="secondary" isLoading={isExtracting} disabled={isSaving} onClick={() => void upload()}>
              Extract receipt details
            </Button>
          </div>
          <div className="space-y-3">
            {extraction && (
              <Badge
                status={extraction.confidenceScore >= 0.75 ? 'success' : 'warning'}
                label={extraction.confidenceScore >= 0.75
                  ? `OCR confidence ${Math.round(extraction.confidenceScore * 100)}%`
                  : `Manual check required (${Math.round(extraction.confidenceScore * 100)}%)`}
              />
            )}
            <Input label="Vendor" value={vendor} onChange={(event) => setVendor(event.target.value)} required maxLength={200} />
            <Input label="Amount" type="number" min="0.01" step="0.01" value={amount} onChange={(event) => setAmount(event.target.value)} required />
            <Input label="Expense date" type="date" value={expenseDate} onChange={(event) => setExpenseDate(event.target.value)} required />
            <Input
              label="Category"
              list="expense-category-options"
              value={category}
              onChange={(event) => setCategory(event.target.value)}
              required
            />
            <datalist id="expense-category-options">
              {categories.map((option) => <option key={option} value={option} />)}
            </datalist>
            <Input label="Notes" value={notes} onChange={(event) => setNotes(event.target.value)} maxLength={10000} />
            {extraction?.requiresManualCheck && (
              <Input
                label="I reviewed and confirmed the extracted details"
                type="checkbox"
                checked={reviewed}
                className="!h-4 !w-4 accent-primary"
                onChange={(event) => setReviewed(event.target.checked)}
              />
            )}
          </div>
        </div>
        <div className="flex justify-end gap-3">
          <Button type="button" variant="secondary" disabled={isSaving} onClick={() => close(false)}>Cancel</Button>
          <Button type="submit" isLoading={isSaving} disabled={!extraction}>Save expense</Button>
        </div>
      </form>
    </Dialog>
  )
}
