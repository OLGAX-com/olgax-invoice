import {
    useCallback,
    useEffect,
    useState,
} from 'react'

import {
    Badge,
    Button,
    DataTable,
    Dialog,
    EmptyState,
    Feedback,
    Input,
} from '../../../components/ui'

import api from '../../../lib/axios'
import { billingErrorMessage } from '../../billing/utils'

import type {
    BankSlip,
    BankSlipReviewRequest,
} from '../bankSlipTypes'

interface Props {
    onReviewed: () => Promise<void>
}

export function AdminBankSlips({ onReviewed }: Props) {
    const [slips, setSlips] = useState<BankSlip[]>([])
    const [selected, setSelected] = useState<BankSlip | null>(null)
    const [imageUrl, setImageUrl] = useState('')
    const [amount, setAmount] = useState('')
    const [reference, setReference] = useState('')
    const [paymentDate, setPaymentDate] = useState('')
    const [reviewNote, setReviewNote] = useState('')
    const [loading, setLoading] = useState(false)
    const [error, setError] = useState('')
    const [message, setMessage] = useState('')

    const loadSlips = useCallback(async () => {
        const { data } = await api.get<BankSlip[]>('/bank-slips')
        setSlips(data)
    }, [])

    useEffect(() => {
        void loadSlips().catch((err: unknown) =>
            setError(billingErrorMessage(err))
        )
    }, [loadSlips])

    const selectedId = selected?.id

    useEffect(() => {
        if (selectedId === undefined) return

        let active = true
        let url = ''

        api.get<Blob>(
            `/bank-slips/${selectedId}/image`,
            { responseType: 'blob' }
        )
            .then(({ data }) => {
                if (!active) return
                url = URL.createObjectURL(data)
                setImageUrl(url)
            })
            .catch((err: unknown) => {
                if (active) setError(billingErrorMessage(err))
            })

        return () => {
            active = false
            if (url) URL.revokeObjectURL(url)
        }
    }, [selectedId])

    const openReview = (slip: BankSlip) => {
        setError('')
        setMessage('')
        setImageUrl('')
        setSelected(slip)
        setAmount(slip.amount === null ? '' : String(slip.amount))
        setReference(slip.paymentReference ?? '')
        setPaymentDate(slip.paymentDate ?? '')
        setReviewNote(slip.reviewNote ?? '')
    }

    const reviewSlip = async (approved: boolean) => {
        if (!selected || selected.status !== 'PENDING' || loading) return

        setError('')
        setMessage('')

        if (!reviewNote.trim()) {
            setError('Please enter a review note.')
            return
        }

        const numericAmount = Number(amount)

        if (
            approved &&
            (
                !Number.isFinite(numericAmount) ||
                numericAmount < 0.01 ||
                !reference.trim() ||
                !paymentDate
            )
        ) {
            setError(
                'Enter a valid amount, payment reference and payment date.'
            )
            return
        }

        const request: BankSlipReviewRequest = {
            approved,
            reviewNote: reviewNote.trim(),
        }

        if (approved) {
            request.amount = numericAmount
            request.paymentReference = reference.trim()
            request.paymentDate = paymentDate
        }

        setLoading(true)

        try {
            const { data } = await api.post<BankSlip>(
                `/bank-slips/${selected.id}/review`,
                request
            )

            setSlips((previous) =>
                previous.map((slip) =>
                    slip.id === data.id ? data : slip
                )
            )

            setSelected(null)
            setImageUrl('')

            setMessage(
                approved
                    ? 'Bank slip approved. Payment recorded successfully.'
                    : 'Bank slip rejected successfully.'
            )

            try {
                await Promise.all([loadSlips(), onReviewed()])
            } catch {
                setError('Review saved. Refresh the page to update all records.')
            }

        } catch (err: unknown) {
            setError(billingErrorMessage(err))
        } finally {
            setLoading(false)
        }
    }

    return (
        <section className="space-y-4 rounded-xl border border-border bg-surface p-5">

            <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                    <h2 className="font-semibold text-text">
                        Bank Slip Verification
                    </h2>

                    <p className="mt-1 text-sm text-muted">
                        Review client bank transfers before recording payments.
                    </p>
                </div>

                <Button
                    variant="secondary"
                    onClick={() => {
                        setError('')
                        void loadSlips().catch((err: unknown) =>
                            setError(billingErrorMessage(err))
                        )
                    }}
                >
                    Refresh
                </Button>
            </div>

            <p className="text-sm text-muted">
                Pending verification: {
                slips.filter((slip) => slip.status === 'PENDING').length
            }
            </p>

            {!selected && error && (
                <Feedback type="error" message={error} />
            )}

            {message && (
                <Feedback type="success" message={message} />
            )}

            {slips.length === 0 ? (
                <EmptyState
                    title="No bank slips"
                    description="Client bank transfer receipts will appear here."
                />
            ) : (
                <DataTable
                    headers={[
                        'Slip ID',
                        'Invoice',
                        'Client',
                        'Uploaded',
                        'Status',
                        'Actions',
                    ]}
                >
                    {slips.map((slip) => (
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

                            <td className="px-4 py-3">
                                {new Date(slip.uploadedAt).toLocaleDateString()}
                            </td>

                            <td className="px-4 py-3">
                                <Badge
                                    status={
                                        slip.status === 'APPROVED'
                                            ? 'success'
                                            : slip.status === 'REJECTED'
                                                ? 'error'
                                                : 'warning'
                                    }
                                    label={slip.status}
                                />
                            </td>

                            <td className="px-4 py-3">
                                <Button
                                    variant="secondary"
                                    onClick={() => openReview(slip)}
                                >
                                    {slip.status === 'PENDING'
                                        ? 'Review'
                                        : 'View'}
                                </Button>
                            </td>

                        </tr>
                    ))}
                </DataTable>
            )}

            <Dialog
                open={selected !== null}
                onOpenChange={(open) => {
                    if (!open && !loading) {
                        setSelected(null)
                        setImageUrl('')
                        setError('')
                    }
                }}
                title="Bank Slip Review"
                description={
                    selected
                        ? `Slip #${selected.id} - Invoice #${selected.invoiceId}`
                        : ''
                }
            >

                {selected && (
                    <div className="max-h-[70vh] space-y-4 overflow-y-auto">

                        {error && (
                            <Feedback type="error" message={error} />
                        )}

                        <Badge
                            status={
                                selected.status === 'APPROVED'
                                    ? 'success'
                                    : selected.status === 'REJECTED'
                                        ? 'error'
                                        : 'warning'
                            }
                            label={selected.status}
                        />

                        <div className="space-y-2">
                            <h3 className="text-sm font-semibold">
                                Original Bank Slip
                            </h3>

                            {imageUrl ? (
                                <img
                                    src={imageUrl}
                                    alt="Uploaded bank transfer receipt"
                                    className="max-h-80 w-full rounded-xl border border-border object-contain"
                                />
                            ) : (
                                <p className="text-sm text-muted">
                                    Loading bank slip image...
                                </p>
                            )}
                        </div>

                        <div className="space-y-2">
                            <h3 className="text-sm font-semibold">
                                OCR Extracted Text
                            </h3>

                            <pre className="max-h-40 overflow-auto whitespace-pre-wrap rounded-lg border border-border p-3 text-xs">
                {selected.ocrRawText ?? 'No OCR text available.'}
              </pre>

                            <p className="text-xs text-muted">
                                OCR may contain errors. Verify all details against
                                the original receipt and bank transaction records.
                            </p>
                        </div>

                        <Input
                            label="Verified payment amount"
                            type="number"
                            min="0.01"
                            step="0.0001"
                            value={amount}
                            disabled={loading || selected.status !== 'PENDING'}
                            onChange={(event) => setAmount(event.target.value)}
                        />

                        <Input
                            label="Payment reference"
                            value={reference}
                            maxLength={255}
                            disabled={loading || selected.status !== 'PENDING'}
                            onChange={(event) => setReference(event.target.value)}
                        />

                        <Input
                            label="Payment date"
                            type="date"
                            value={paymentDate}
                            disabled={loading || selected.status !== 'PENDING'}
                            onChange={(event) => setPaymentDate(event.target.value)}
                        />

                        <label className="flex flex-col gap-2 text-sm">
                            Review note

                            <textarea
                                value={reviewNote}
                                maxLength={1000}
                                rows={3}
                                disabled={loading || selected.status !== 'PENDING'}
                                onChange={(event) =>
                                    setReviewNote(event.target.value)
                                }
                                className="rounded-input border border-border bg-surface p-3"
                                placeholder="Enter verification or rejection details"
                            />
                        </label>

                        {selected.paymentId !== null && (
                            <p className="text-sm text-muted">
                                Recorded payment ID: #{selected.paymentId}
                            </p>
                        )}

                        {selected.status === 'PENDING' && (
                            <div className="flex flex-wrap justify-end gap-3">

                                <Button
                                    variant="secondary"
                                    disabled={loading}
                                    onClick={() => void reviewSlip(false)}
                                >
                                    Reject
                                </Button>

                                <Button
                                    disabled={loading || !imageUrl}
                                    isLoading={loading}
                                    onClick={() => void reviewSlip(true)}
                                >
                                    Approve & Record Payment
                                </Button>

                            </div>
                        )}

                    </div>
                )}

            </Dialog>

        </section>
    )
}