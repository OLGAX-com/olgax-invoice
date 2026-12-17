
import { useState, type FormEvent } from 'react'
import {
    Badge,
    Button,
    Dialog,
    Feedback,
    Input,
} from '../ui'
import api from '../../lib/axios'

interface Props {
    organizationId: number
    onClose: () => void
    onSaved: () => void
}

interface OcrExtraction {
    vendor: string | null
    amount: number | null
    expenseDate: string | null
    suggestedCategory: string | null
    rawText: string
    confidence: number
    requiresManualCheck: boolean
}

interface Receipt {
    id: number
    originalFileName: string
    reviewed: boolean
    expenseId: number | null
}

interface UploadResponse {
    receipt: Receipt
    extractedData: OcrExtraction
}

const categories = [
    'Travel',
    'Utilities',
    'Software',
    'Office Supplies',
    'Meals',
    'General',
]

function today() {
    const date = new Date()

    return `${date.getFullYear()}-${String(
        date.getMonth() + 1
    ).padStart(2, '0')}-${String(
        date.getDate()
    ).padStart(2, '0')}`
}

function getError(error: unknown) {
    const e = error as {
        response?: { data?: { message?: string } }
        message?: string
    }

    return e.response?.data?.message
        || e.message
        || 'Request failed.'
}

export function OcrReceiptModal({
                                    organizationId,
                                    onClose,
                                    onSaved,
                                }: Props) {

    const [file, setFile] = useState<File | null>(null)

    const [receipt, setReceipt] =
        useState<Receipt | null>(null)

    const [extracted, setExtracted] =
        useState<OcrExtraction | null>(null)

    const [vendor, setVendor] = useState('')
    const [amount, setAmount] = useState('')
    const [expenseDate, setExpenseDate] = useState('')
    const [category, setCategory] = useState('General')
    const [description, setDescription] = useState('')

    const [uploading, setUploading] = useState(false)
    const [saving, setSaving] = useState(false)
    const [error, setError] = useState('')

    const uploadReceipt = async () => {

        setError('')

        if (!file) {
            setError('Please select a receipt image.')
            return
        }

        if (!['image/jpeg', 'image/png'].includes(file.type)) {
            setError('Only JPG and PNG images are supported.')
            return
        }

        if (file.size > 5 * 1024 * 1024) {
            setError('Receipt image must be smaller than 5 MB.')
            return
        }

        setUploading(true)

        try {
            const formData = new FormData()
            formData.append('file', file)

            const { data } = await api.post<UploadResponse>(
                '/receipts',
                formData,
                { params: { organizationId } }
            )

            setReceipt(data.receipt)
            setExtracted(data.extractedData)

            const result = data.extractedData

            setVendor(result.vendor ?? '')

            setAmount(
                result.amount != null
                    ? String(result.amount)
                    : ''
            )

            setExpenseDate(result.expenseDate ?? '')

            setCategory(
                result.suggestedCategory || 'General'
            )

            setDescription(
                `Receipt: ${data.receipt.originalFileName}`
                    .slice(0, 1000)
            )

        } catch (e) {
            setError(getError(e))
        } finally {
            setUploading(false)
        }
    }

    const saveExpense = async (
        event: FormEvent<HTMLFormElement>
    ) => {

        event.preventDefault()

        if (!receipt || saving) return

        setError('')

        if (!vendor.trim()) {
            setError('Please enter the vendor name.')
            return
        }

        if (!Number.isFinite(Number(amount))
            || Number(amount) <= 0) {
            setError('Please enter a valid expense amount.')
            return
        }

        setSaving(true)

        try {

            await api.post(
                `/receipts/${receipt.id}/review`,
                {
                    vendor: vendor.trim(),
                    amount: Number(amount),
                    category,
                    expenseDate,
                    description: description.trim(),
                },
                { params: { organizationId } }
            )

            onSaved()

        } catch (e) {
            setError(getError(e))
        } finally {
            setSaving(false)
        }
    }

    return (

        <Dialog
            open={true}
            onOpenChange={(open) => {
                if (!open && !uploading && !saving) {
                    onClose()
                }
            }}
            title="Upload expense receipt"
            description="Extract receipt details using OCR and verify them before saving."
        >

            <div className="space-y-4 max-h-[65vh] overflow-y-auto pr-2">

                {error && (
                    <Feedback type="error" message={error} />
                )}

                {!extracted && (

                    <div className="space-y-4">

                        <div className="rounded-lg border-2 border-dashed border-border p-6">

                            <p className="font-medium">
                                Select receipt image
                            </p>

                            <p className="text-sm text-muted mt-1">
                                JPG or PNG, maximum 5 MB
                            </p>

                            <input
                                type="file"
                                accept="image/jpeg,image/png"
                                disabled={uploading}
                                onChange={(event) => {
                                    setFile(
                                        event.target.files?.[0] ?? null
                                    )
                                    setError('')
                                }}
                                className="mt-4 block w-full text-sm"
                            />

                            {file && (
                                <p className="mt-3 text-sm">
                                    Selected: {file.name}
                                </p>
                            )}

                        </div>

                        <div className="flex justify-end gap-3">

                            <Button
                                variant="secondary"
                                disabled={uploading}
                                onClick={onClose}
                            >
                                Cancel
                            </Button>

                            <Button
                                disabled={!file}
                                isLoading={uploading}
                                loadingText="Extracting receipt..."
                                onClick={() => void uploadReceipt()}
                            >
                                Extract with OCR
                            </Button>

                        </div>

                    </div>

                )}

                {extracted && receipt && (

                    <form
                        className="space-y-4"
                        onSubmit={saveExpense}
                    >

                        <div className="rounded-lg border border-border p-4 space-y-2">

                            <p className="font-medium">
                                OCR extraction completed
                            </p>

                            <p className="text-sm text-muted">
                                Receipt #{receipt.id}
                            </p>

                            <p className="text-sm">
                                OCR confidence:{' '}
                                <strong>
                                    {(Number(extracted.confidence) * 100).toFixed(1)}%
                                </strong>
                            </p>

                            <Badge
                                status={
                                    extracted.requiresManualCheck
                                        ? 'warning'
                                        : 'success'
                                }
                                label={
                                    extracted.requiresManualCheck
                                        ? 'Manual check required'
                                        : 'Extraction completed'
                                }
                            />

                        </div>

                        <p className="text-sm text-muted">
                            Please compare the extracted values with
                            the original receipt before confirming.
                        </p>

                        <Input
                            label="Vendor"
                            value={vendor}
                            maxLength={255}
                            required
                            onChange={(event) =>
                                setVendor(event.target.value)
                            }
                        />

                        <Input
                            label="Amount (LKR)"
                            type="number"
                            min="0.01"
                            step="0.01"
                            value={amount}
                            required
                            onChange={(event) =>
                                setAmount(event.target.value)
                            }
                        />

                        <Input
                            label="Expense date"
                            type="date"
                            value={expenseDate}
                            max={today()}
                            required
                            onChange={(event) =>
                                setExpenseDate(event.target.value)
                            }
                        />

                        <div className="flex flex-col gap-1.5">

                            <label
                                htmlFor="ocr-category"
                                className="text-sm font-medium"
                            >
                                Category
                            </label>

                            <select
                                id="ocr-category"
                                value={category}
                                onChange={(event) =>
                                    setCategory(event.target.value)
                                }
                                className="h-[45px] px-3.5 rounded-input border border-border bg-surface text-sm"
                                required
                            >

                                {Array.from(
                                    new Set([...categories, category])
                                ).map((item) => (

                                    <option key={item} value={item}>
                                        {item}
                                    </option>

                                ))}

                            </select>

                        </div>

                        <div className="flex flex-col gap-1.5">

                            <label
                                htmlFor="ocr-description"
                                className="text-sm font-medium"
                            >
                                Description
                            </label>

                            <textarea
                                id="ocr-description"
                                value={description}
                                maxLength={1000}
                                rows={2}
                                onChange={(event) =>
                                    setDescription(event.target.value)
                                }
                                className="rounded-input border border-border bg-surface p-3 text-sm"
                            />

                        </div>

                        <details className="rounded-lg border border-border p-3">

                            <summary className="cursor-pointer text-sm font-medium">
                                View extracted receipt text
                            </summary>

                            <pre className="mt-3 max-h-40 overflow-auto whitespace-pre-wrap break-words text-xs">
                {extracted.rawText || 'No text extracted.'}
              </pre>

                        </details>

                        <div className="flex flex-wrap justify-end gap-3">

                            <Button
                                type="button"
                                variant="secondary"
                                disabled={saving}
                                onClick={onClose}
                            >
                                Close
                            </Button>

                            <Button
                                type="submit"
                                isLoading={saving}
                                loadingText="Saving expense..."
                            >
                                Confirm & Save Expense
                            </Button>

                        </div>

                    </form>

                )}

            </div>

        </Dialog>
    )
}
