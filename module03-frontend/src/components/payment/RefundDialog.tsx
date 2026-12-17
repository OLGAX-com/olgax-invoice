
import { useEffect, useState, type FormEvent } from 'react'
import { Button, Dialog, Input, Feedback } from '../ui'
import api from '../../lib/axios'

interface Refund {
    id: number
    amount: number
    reason: string
}

interface Props {
    paymentId: number
    paymentAmount: number
    organizationId: number
    onClose: () => void
    onSaved: () => void
}

const money = (amount: number) =>
    new Intl.NumberFormat('en-LK', {
        style: 'currency',
        currency: 'LKR',
    }).format(amount)

export function RefundDialog({
                                 paymentId,
                                 paymentAmount,
                                 organizationId,
                                 onClose,
                                 onSaved,
                             }: Props) {
    const [refunds, setRefunds] = useState<Refund[]>([])
    const [amount, setAmount] = useState('')
    const [reason, setReason] = useState('')
    const [error, setError] = useState('')
    const [loading, setLoading] = useState(false)
    const [historyReady, setHistoryReady] = useState(false)

    useEffect(() => {
        api.get<Refund[]>(`/payments/${paymentId}/refunds`, {
            params: { organizationId },
        })
            .then(({ data }) => {
                setRefunds(data)
                setHistoryReady(true)
            })
            .catch(() => {
                setError('Unable to load refund history.')
            })
    }, [paymentId, organizationId])

    const totalRefunded = refunds.reduce(
        (sum, refund) => sum + Number(refund.amount), 0
    )

    const remaining = Math.max(
        0,
        Math.round((paymentAmount - totalRefunded) * 100) / 100
    )

    const submitRefund = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault()
        setError('')

        if (!historyReady || Number(amount) <= 0 || Number(amount) > remaining) {
            setError('Enter a valid refundable amount.')
            return
        }

        setLoading(true)

        try {
            await api.post(
                `/payments/${paymentId}/refunds`,
                {
                    amount: Number(amount),
                    reason: reason.trim(),
                },
                { params: { organizationId } }
            )

            onSaved()
        } catch (error: unknown) {
            const e = error as {
                response?: { data?: { message?: string } }
            }

            setError(
                e.response?.data?.message || 'Refund recording failed.'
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
            title="Record confirmed refund"
            description={`Record money already returned for payment #${paymentId}.`}
        >
            <form className="space-y-4" onSubmit={submitRefund}>
                {error && <Feedback type="error" message={error} />}

                <div className="rounded-card border border-border bg-canvas p-4 space-y-2 text-sm">
                    <p>Original payment: <strong>{money(paymentAmount)}</strong></p>
                    {historyReady ? (
                        <>
                            <p>Total refunded: <strong>{money(totalRefunded)}</strong></p>
                            <p>Refundable balance: <strong>{money(remaining)}</strong></p>
                        </>
                    ) : (
                        <p>Refund history unavailable or loading.</p>
                    )}
                </div>

                <Input
                    label="Refund amount"
                    type="number"
                    min="0.01"
                    max={remaining}
                    step="0.01"
                    value={amount}
                    onChange={(event) => setAmount(event.target.value)}
                    required
                />

                <Input
                    label="Refund reason"
                    value={reason}
                    maxLength={255}
                    onChange={(event) => setReason(event.target.value)}
                    required
                />

                {refunds.length > 0 && (
                    <div className="space-y-2">
                        <h3 className="text-sm font-semibold">Refund history</h3>

                        <div className="max-h-32 overflow-y-auto">
                            {refunds.map((refund, index) => (
                                <div
                                    key={refund.id ?? index}
                                    className="border-b border-border py-2 text-sm"
                                >
                                    <strong>{money(Number(refund.amount))}</strong>
                                    <p className="text-muted">{refund.reason}</p>
                                </div>
                            ))}
                        </div>
                    </div>
                )}

                <div className="flex justify-end gap-3">
                    <Button
                        type="button"
                        variant="secondary"
                        disabled={loading}
                        onClick={onClose}
                    >
                        Cancel
                    </Button>

                    <Button
                        type="submit"
                        isLoading={loading}
                        loadingText="Recording..."
                        disabled={!historyReady || remaining <= 0}
                    >
                        Record refund
                    </Button>
                </div>
            </form>
        </Dialog>
    )
}
