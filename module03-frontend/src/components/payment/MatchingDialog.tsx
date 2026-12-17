
import { useState, type FormEvent } from 'react'
import { Badge, Button, Dialog, Feedback, Input } from '../ui'
import api from '../../lib/axios'

interface MatchingResult {
    paymentId: number
    invoiceId: number
    invoiceAmount: number
    totalPaid: number
    totalRefunded: number
    netPaid: number
    outstandingAmount: number
    matchStatus: string
}

interface Props {
    paymentId: number
    existingInvoiceId: number | null
    organizationId: number
    onClose: () => void
    onSaved: () => void
}

const money = (amount: number) =>
    new Intl.NumberFormat('en-LK', {
        style: 'currency',
        currency: 'LKR',
    }).format(amount)

export function MatchingDialog({
                                   paymentId,
                                   existingInvoiceId,
                                   organizationId,
                                   onClose,
                                   onSaved,
                               }: Props) {
    const [invoiceId, setInvoiceId] = useState(
        existingInvoiceId ? String(existingInvoiceId) : ''
    )

    const [invoiceAmount, setInvoiceAmount] = useState('')
    const [result, setResult] = useState<MatchingResult | null>(null)
    const [error, setError] = useState('')
    const [loading, setLoading] = useState(false)

    const matchPayment = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault()
        setError('')
        setResult(null)
        setLoading(true)

        try {
            const { data } = await api.put<MatchingResult>(
                `/payments/${paymentId}/match`,
                {
                    invoiceId: Number(invoiceId),
                    invoiceAmount: Number(invoiceAmount),
                },
                { params: { organizationId } }
            )

            setResult(data)
            onSaved()
        } catch (error: unknown) {
            const e = error as {
                response?: { data?: { message?: string } }
            }

            setError(
                e.response?.data?.message || 'Payment matching failed.'
            )
        } finally {
            setLoading(false)
        }
    }

    return (
        <Dialog
            open={true}
            onOpenChange={(open) => {
                if (!open && !loading) onClose()
            }}
            title="Match payment"
            description={`Match payment #${paymentId} against an invoice.`}
        >
            <form className="space-y-4" onSubmit={matchPayment}>
                {error && <Feedback type="error" message={error} />}

                <Input
                    label="Invoice ID"
                    type="number"
                    min="1"
                    value={invoiceId}
                    onChange={(event) => setInvoiceId(event.target.value)}
                    required
                />

                <Input
                    label="Invoice amount"
                    type="number"
                    min="0.01"
                    step="0.01"
                    value={invoiceAmount}
                    onChange={(event) => setInvoiceAmount(event.target.value)}
                    required
                />

                {result && (
                    <div className="rounded-card border border-border bg-canvas p-4 space-y-2 text-sm">
                        <div className="flex justify-between items-center">
                            <strong>Matching result</strong>

                            <Badge
                                status={
                                    result.matchStatus === 'MATCHED'
                                        ? 'success'
                                        : result.matchStatus === 'MISMATCH'
                                            ? 'error'
                                            : 'warning'
                                }
                                label={result.matchStatus}
                            />
                        </div>

                        <p>Invoice amount: {money(result.invoiceAmount)}</p>
                        <p>Total paid: {money(result.totalPaid)}</p>
                        <p>Total refunded: {money(result.totalRefunded)}</p>
                        <p>Net paid: {money(result.netPaid)}</p>

                        <p className="font-semibold">
                            Outstanding: {money(result.outstandingAmount)}
                        </p>
                    </div>
                )}

                <div className="flex justify-end gap-3">
                    <Button
                        type="button"
                        variant="secondary"
                        disabled={loading}
                        onClick={onClose}
                    >
                        {result ? 'Close' : 'Cancel'}
                    </Button>

                    <Button
                        type="submit"
                        isLoading={loading}
                        loadingText="Matching..."
                    >
                        Match payment
                    </Button>
                </div>
            </form>
        </Dialog>
    )
}
