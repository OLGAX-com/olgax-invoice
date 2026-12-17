
import { useEffect, useState, type FormEvent } from 'react'
import {
    Badge,
    Button,
    DataTable,
    Dialog,
    EmptyState,
    Feedback,
    Input,
    MetricCard,
    SectionHeading,
} from '../components/ui'
import api from '../lib/axios'

interface BankSlip {
    id: number
    organizationId: number
    invoiceId: number
    clientId: number
    amount: number | null
    reference: string | null
    paidAt: string | null
    originalFileName: string
    rawText: string | null
    ocrConfidence: number | null
    requiresManualCheck: boolean
    status: 'PENDING' | 'APPROVED' | 'REJECTED'
    paymentId: number | null
    reviewNote: string | null
    uploadedAt: string
    reviewedAt: string | null
}

const organizationId = 1

const money = (amount: number) =>
    new Intl.NumberFormat('en-LK', {
        style: 'currency',
        currency: 'LKR',
    }).format(amount)

function getError(error: unknown) {
    const e = error as {
        response?: { data?: { message?: string } }
        message?: string
    }

    return e.response?.data?.message
        || e.message
        || 'Request failed.'
}

function badgeStatus(status: string) {
    if (status === 'APPROVED') return 'success' as const
    if (status === 'REJECTED') return 'error' as const
    return 'warning' as const
}

export function BankSlipsPage() {

    const [slips, setSlips] = useState<BankSlip[]>([])
    const [search, setSearch] = useState('')
    const [statusFilter, setStatusFilter] = useState('ALL')

    const [uploadOpen, setUploadOpen] = useState(false)
    const [selected, setSelected] = useState<BankSlip | null>(null)

    const [invoiceId, setInvoiceId] = useState('')
    const [clientId, setClientId] = useState('')
    const [file, setFile] = useState<File | null>(null)

    const [amount, setAmount] = useState('')
    const [reference, setReference] = useState('')
    const [paidAt, setPaidAt] = useState('')
    const [reviewNote, setReviewNote] = useState('')
    const [verified, setVerified] = useState(false)

    const [loading, setLoading] = useState(true)
    const [saving, setSaving] = useState(false)
    const [error, setError] = useState('')
    const [message, setMessage] = useState('')

    const loadSlips = async () => {
        setLoading(true)

        try {
            const { data } = await api.get<BankSlip[]>(
                '/bank-slips',
                { params: { organizationId } }
            )

            setSlips(data)
        } catch (e) {
            setError(getError(e))
        } finally {
            setLoading(false)
        }
    }

    useEffect(() => {
        void loadSlips()
    }, [])

    const pendingCount = slips.filter(
        (item) => item.status === 'PENDING'
    ).length

    const approvedCount = slips.filter(
        (item) => item.status === 'APPROVED'
    ).length

    const rejectedCount = slips.filter(
        (item) => item.status === 'REJECTED'
    ).length

    const filteredSlips = slips.filter((item) => {
        const matchesStatus =
            statusFilter === 'ALL'
            || item.status === statusFilter

        const matchesSearch = [
            item.id,
            item.invoiceId,
            item.clientId,
            item.reference,
            item.originalFileName,
            item.status,
        ].join(' ').toLowerCase()
            .includes(search.trim().toLowerCase())

        return matchesStatus && matchesSearch
    })

    const openReview = (slip: BankSlip) => {
        setSelected(slip)
        setAmount(
            slip.amount != null ? String(slip.amount) : ''
        )
        setReference(slip.reference ?? '')
        setPaidAt(slip.paidAt?.slice(0, 19) ?? '')
        setReviewNote(slip.reviewNote ?? '')
        setVerified(false)
        setError('')
    }

    const uploadSlip = async (
        event: FormEvent<HTMLFormElement>
    ) => {
        event.preventDefault()
        setError('')
        setMessage('')

        if (!file) {
            setError('Please select a bank slip image.')
            return
        }

        if (!['image/jpeg', 'image/png'].includes(file.type)) {
            setError('Only JPG and PNG images are supported.')
            return
        }

        if (file.size > 5 * 1024 * 1024) {
            setError('Maximum file size is 5 MB.')
            return
        }

        setSaving(true)

        try {
            const formData = new FormData()
            formData.append('file', file)

            const { data } = await api.post<BankSlip>(
                '/bank-slips',
                formData,
                {
                    params: {
                        organizationId,
                        invoiceId: Number(invoiceId),
                        clientId: Number(clientId),
                    },
                }
            )

            setUploadOpen(false)
            setMessage('Bank slip uploaded successfully.')
            openReview(data)
            await loadSlips()

        } catch (e) {
            setError(getError(e))
        } finally {
            setSaving(false)
        }
    }

    const reviewSlip = async (approved: boolean) => {
        if (!selected || saving) return

        setError('')
        setMessage('')

        if (approved) {
            if (!verified) {
                setError('Confirm that the bank transfer was verified.')
                return
            }

            if (!Number.isFinite(Number(amount))
                || Number(amount) <= 0
                || !reference.trim()
                || !paidAt) {
                setError('Enter valid amount, reference and payment date.')
                return
            }

            if (new Date(paidAt).getTime() > Date.now()) {
                setError('Payment date cannot be in the future.')
                return
            }
        }

        if (!approved && !reviewNote.trim()) {
            setError('Please enter the rejection reason.')
            return
        }

        setSaving(true)

        try {
            const payload = approved
                ? {
                    approved: true,
                    amount: Number(amount),
                    reference: reference.trim(),
                    paidAt: paidAt.length === 16
                        ? `${paidAt}:00`
                        : paidAt,
                    reviewNote: reviewNote.trim(),
                }
                : {
                    approved: false,
                    reviewNote: reviewNote.trim(),
                }

            await api.post(
                `/bank-slips/${selected.id}/review`,
                payload,
                { params: { organizationId } }
            )

            setSelected(null)

            setMessage(
                approved
                    ? 'Bank slip approved and payment recorded.'
                    : 'Bank slip rejected successfully.'
            )

            await loadSlips()

        } catch (e) {
            setError(getError(e))
        } finally {
            setSaving(false)
        }
    }

    return (
        <div className="space-y-6">

            <SectionHeading
                title="Bank slips"
                subtitle="Upload and verify bank transfer receipts."
                action={
                    <Button
                        onClick={() => {
                            setInvoiceId('')
                            setClientId('')
                            setFile(null)
                            setError('')
                            setMessage('')
                            setUploadOpen(true)
                        }}
                    >
                        Upload Bank Slip
                    </Button>
                }
            />

            {error && (
                <Feedback type="error" message={error} />
            )}

            {message && (
                <Feedback type="success" message={message} />
            )}

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">

                <MetricCard
                    label="Total slips"
                    value={slips.length}
                    context="Uploaded bank slips"
                />

                <MetricCard
                    label="Pending"
                    value={pendingCount}
                    context="Awaiting verification"
                />

                <MetricCard
                    label="Approved"
                    value={approvedCount}
                    context="Verified bank slips"
                />

                <MetricCard
                    label="Rejected"
                    value={rejectedCount}
                    context="Rejected submissions"
                />

            </div>

            <div className="grid gap-4 lg:grid-cols-2">

                <Input
                    label="Search bank slips"
                    type="search"
                    value={search}
                    placeholder="Invoice, reference or file name"
                    onChange={(event) =>
                        setSearch(event.target.value)
                    }
                />

                <div className="flex flex-col gap-1.5">

                    <label
                        htmlFor="slip-status"
                        className="text-sm font-medium"
                    >
                        Status
                    </label>

                    <select
                        id="slip-status"
                        value={statusFilter}
                        onChange={(event) =>
                            setStatusFilter(event.target.value)
                        }
                        className="h-[45px] px-3.5 rounded-input border border-border bg-surface text-sm"
                    >
                        <option value="ALL">All statuses</option>
                        <option value="PENDING">Pending</option>
                        <option value="APPROVED">Approved</option>
                        <option value="REJECTED">Rejected</option>
                    </select>

                </div>

            </div>

            <Button
                variant="secondary"
                isLoading={loading}
                onClick={() => {
                    setError('')
                    void loadSlips()
                }}
            >
                Refresh
            </Button>

            {loading ? (
                <p className="py-6 text-sm text-muted">
                    Loading bank slips...
                </p>
            ) : filteredSlips.length === 0 ? (
                <EmptyState
                    title="No matching bank slips"
                    description="Upload a bank slip or change the selected filters."
                />
            ) : (

                <DataTable
                    headers={[
                        'Slip ID',
                        'Invoice',
                        'Client',
                        'Amount',
                        'Reference',
                        'Status',
                        'Payment',
                        'Actions',
                    ]}
                >

                    {filteredSlips.map((slip) => (

                        <tr key={slip.id}>

                            <td className="px-4 py-3">
                                #{slip.id}
                            </td>

                            <td className="px-4 py-3">
                                #{slip.invoiceId}
                            </td>

                            <td className="px-4 py-3">
                                #{slip.clientId}
                            </td>

                            <td className="px-4 py-3 whitespace-nowrap">
                                {slip.amount != null
                                    ? money(Number(slip.amount))
                                    : 'Not extracted'}
                            </td>

                            <td className="px-4 py-3">
                                {slip.reference || '—'}
                            </td>

                            <td className="px-4 py-3">
                                <Badge
                                    status={badgeStatus(slip.status)}
                                    label={slip.status}
                                />
                            </td>

                            <td className="px-4 py-3">
                                {slip.paymentId != null
                                    ? `#${slip.paymentId}`
                                    : '—'}
                            </td>

                            <td className="px-4 py-3">

                                <Button
                                    variant="secondary"
                                    onClick={() => openReview(slip)}
                                >
                                    {slip.status === 'PENDING'
                                        ? 'Review'
                                        : 'View details'}
                                </Button>

                            </td>

                        </tr>

                    ))}

                </DataTable>

            )}

            <Dialog
                open={uploadOpen}
                onOpenChange={(open) => {
                    if (!saving) setUploadOpen(open)
                }}
                title="Upload bank slip"
                description="Select a bank transfer receipt for OCR extraction."
            >

                <div className="max-h-[65vh] overflow-y-auto pr-2">

                    <form
                        className="space-y-4"
                        onSubmit={uploadSlip}
                    >

                        {error && (
                            <Feedback type="error" message={error} />
                        )}

                        <Input
                            label="Invoice ID"
                            type="number"
                            min="1"
                            step="1"
                            value={invoiceId}
                            required
                            onChange={(event) =>
                                setInvoiceId(event.target.value)
                            }
                        />

                        <Input
                            label="Client ID"
                            type="number"
                            min="1"
                            step="1"
                            value={clientId}
                            required
                            onChange={(event) =>
                                setClientId(event.target.value)
                            }
                        />

                        <div className="rounded-lg border-2 border-dashed border-border p-5">

                            <p className="font-medium">
                                Bank slip image
                            </p>

                            <p className="text-sm text-muted">
                                JPG or PNG, maximum 5 MB
                            </p>

                            <input
                                type="file"
                                accept="image/jpeg,image/png"
                                required
                                disabled={saving}
                                onChange={(event) =>
                                    setFile(event.target.files?.[0] ?? null)
                                }
                                className="mt-4 block w-full text-sm"
                            />

                        </div>

                        <div className="flex justify-end gap-3">

                            <Button
                                type="button"
                                variant="secondary"
                                disabled={saving}
                                onClick={() => setUploadOpen(false)}
                            >
                                Cancel
                            </Button>

                            <Button
                                type="submit"
                                isLoading={saving}
                                loadingText="Extracting bank slip..."
                            >
                                Upload & Extract
                            </Button>

                        </div>

                    </form>

                </div>

            </Dialog>

            {selected && (

                <Dialog
                    open={true}
                    onOpenChange={(open) => {
                        if (!open && !saving) setSelected(null)
                    }}
                    title={`Bank slip #${selected.id}`}
                    description="Review the extracted details and verify the bank transfer."
                >

                    <div className="space-y-4 max-h-[65vh] overflow-y-auto pr-2">

                        {error && (
                            <Feedback type="error" message={error} />
                        )}

                        <div className="rounded-lg border border-border p-4 space-y-2">

                            <Badge
                                status={badgeStatus(selected.status)}
                                label={selected.status}
                            />

                            <p className="text-sm">
                                Invoice: #{selected.invoiceId}
                            </p>

                            <p className="text-sm">
                                Client: #{selected.clientId}
                            </p>

                            <p className="text-sm break-words">
                                File: {selected.originalFileName}
                            </p>

                            <p className="text-sm">
                                OCR confidence:{' '}
                                <strong>
                                    {selected.ocrConfidence != null
                                        ? `${(Number(selected.ocrConfidence) * 100).toFixed(1)}%`
                                        : 'Unavailable'}
                                </strong>
                            </p>

                            {selected.requiresManualCheck && (
                                <Badge
                                    status="warning"
                                    label="Manual check required"
                                />
                            )}

                            {selected.paymentId != null && (
                                <p className="text-sm">
                                    Payment ID: #{selected.paymentId}
                                </p>
                            )}

                        </div>

                        <Input
                            label="Amount (LKR)"
                            type="number"
                            min="0.01"
                            step="0.01"
                            value={amount}
                            disabled={selected.status !== 'PENDING'}
                            onChange={(event) =>
                                setAmount(event.target.value)
                            }
                        />

                        <Input
                            label="Bank reference"
                            value={reference}
                            maxLength={255}
                            disabled={selected.status !== 'PENDING'}
                            onChange={(event) =>
                                setReference(event.target.value)
                            }
                        />

                        <Input
                            label="Payment date and time"
                            type="datetime-local"
                            value={paidAt}
                            disabled={selected.status !== 'PENDING'}
                            onChange={(event) =>
                                setPaidAt(event.target.value)
                            }
                        />

                        <div className="flex flex-col gap-1.5">

                            <label
                                htmlFor="review-note"
                                className="text-sm font-medium"
                            >
                                Review note
                            </label>

                            <textarea
                                id="review-note"
                                rows={3}
                                maxLength={1000}
                                value={reviewNote}
                                disabled={selected.status !== 'PENDING'}
                                onChange={(event) =>
                                    setReviewNote(event.target.value)
                                }
                                className="rounded-input border border-border bg-surface p-3 text-sm"
                            />

                        </div>

                        <details className="rounded-lg border border-border p-3">

                            <summary className="cursor-pointer text-sm font-medium">
                                View extracted bank slip text
                            </summary>

                            <pre className="mt-3 max-h-40 overflow-auto whitespace-pre-wrap break-words text-xs">
                {selected.rawText || 'No text extracted.'}
              </pre>

                        </details>

                        {selected.status === 'PENDING' && (

                            <div className="rounded-lg border border-border p-3 space-y-3">

                                <p className="text-sm text-muted">
                                    OCR alone does not confirm that money
                                    was received. Check the actual bank
                                    transaction before approving.
                                </p>

                                <label className="flex items-start gap-2 text-sm">

                                    <input
                                        type="checkbox"
                                        checked={verified}
                                        onChange={(event) =>
                                            setVerified(event.target.checked)
                                        }
                                    />

                                    I have verified the bank transfer.

                                </label>

                            </div>

                        )}

                        <div className="flex flex-wrap justify-end gap-2">

                            <Button
                                variant="secondary"
                                disabled={saving}
                                onClick={() => setSelected(null)}
                            >
                                Close
                            </Button>

                            {selected.status === 'PENDING' && (

                                <>

                                    <Button
                                        variant="secondary"
                                        disabled={saving}
                                        onClick={() => void reviewSlip(false)}
                                    >
                                        Reject
                                    </Button>

                                    <Button
                                        disabled={!verified}
                                        isLoading={saving}
                                        onClick={() => void reviewSlip(true)}
                                    >
                                        Approve & Record Payment
                                    </Button>

                                </>

                            )}

                        </div>

                    </div>

                </Dialog>

            )}

        </div>
    )
}
