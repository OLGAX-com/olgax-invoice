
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
import { RefundDialog } from '../components/payment/RefundDialog'
import { MatchingDialog } from '../components/payment/MatchingDialog'

interface Payment {
    id: number
    organizationId: number
    invoiceId: number | null
    clientId: number
    amount: number
    method: string
    reference: string
    matchStatus: string
    paidAt: string
    createdAt: string
}

const organizationId = 1

const money = (amount: number) =>
    new Intl.NumberFormat('en-LK', {
        style: 'currency',
        currency: 'LKR',
    }).format(amount)

function statusStyle(status: string) {
    if (status === 'MATCHED') return 'success' as const
    if (status === 'MISMATCH') return 'error' as const
    return 'warning' as const
}

function errorMessage(error: unknown): string {
    const e = error as {
        response?: { data?: { message?: string } }
        message?: string
    }

    return e.response?.data?.message
        || e.message
        || 'Request failed.'
}

export function PaymentsPage() {
    const [payments, setPayments] = useState<Payment[]>([])
    const [search, setSearch] = useState('')
    const [recordOpen, setRecordOpen] = useState(false)
    const [refundPayment, setRefundPayment] = useState<Payment | null>(null)
    const [matchingPayment, setMatchingPayment] = useState<Payment | null>(null)
    const [invoiceId, setInvoiceId] = useState('')
    const [clientId, setClientId] = useState('')
    const [amount, setAmount] = useState('')
    const [method, setMethod] = useState('CASH')
    const [reference, setReference] = useState('')
    const [paidAt, setPaidAt] = useState('')
    const [error, setError] = useState('')
    const [message, setMessage] = useState('')
    const [loading, setLoading] = useState(false)

    const loadPayments = async () => {
        const { data } = await api.get<Payment[]>('/payments', {
            params: { organizationId },
        })
        setPayments(data)
    }

    useEffect(() => {
        loadPayments().catch((e) => setError(errorMessage(e)))
    }, [])

    const filteredPayments = payments.filter((payment) =>
        [
            payment.id,
            payment.invoiceId,
            payment.clientId,
            payment.method,
            payment.reference,
            payment.matchStatus,
        ].join(' ').toLowerCase().includes(search.trim().toLowerCase())
    )

    const total = payments.reduce(
        (sum, payment) => sum + Number(payment.amount), 0
    )

    const pending = payments.filter(
        (payment) => payment.matchStatus === 'PARTIAL'
            || payment.matchStatus === 'FLAGGED'
    ).length

    const flagged = payments.filter(
        (payment) => payment.matchStatus === 'FLAGGED'
            || payment.matchStatus === 'MISMATCH'
    ).length

    const recordPayment = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault()
        setError('')
        setMessage('')
        setLoading(true)

        try {
            await api.post('/payments', {
                organizationId,
                invoiceId: invoiceId ? Number(invoiceId) : null,
                clientId: Number(clientId),
                amount: Number(amount),
                method,
                reference: reference.trim(),
                paidAt: paidAt.length === 16 ? `${paidAt}:00` : paidAt,
            })

            setRecordOpen(false)
            setInvoiceId('')
            setClientId('')
            setAmount('')
            setReference('')
            setPaidAt('')
            setMessage('Payment recorded successfully.')

            await loadPayments()
        } catch (e) {
            setError(errorMessage(e))
        } finally {
            setLoading(false)
        }
    }

    const downloadReceipt = async (id: number) => {
        setError('')

        try {
            const response = await api.get(`/payments/${id}/receipt`, {
                params: { organizationId },
                responseType: 'blob',
            })

            const url = URL.createObjectURL(response.data)
            const link = document.createElement('a')

            link.href = url
            link.download = `Payment-Receipt-${id}.pdf`

            document.body.appendChild(link)
            link.click()
            link.remove()

            setTimeout(() => URL.revokeObjectURL(url), 1000)
        } catch (e) {
            setError(errorMessage(e))
        }
    }

    return (
        <div className="space-y-6">
            <SectionHeading
                title="Payments"
                subtitle="Record invoice payments and monitor payment matching."
                action={
                    <Button onClick={() => {
                        setError('')
                        setMessage('')
                        setRecordOpen(true)
                    }}>
                        Record Payment
                    </Button>
                }
            />

            {error && <Feedback type="error" message={error} />}
            {message && <Feedback type="success" message={message} />}

            <div className="grid grid-cols-1 gap-4 lg:grid-cols-2 xl:grid-cols-3">
                <MetricCard
                    label="Total recorded"
                    value={money(total)}
                    context="Gross recorded payments"
                />
                <MetricCard
                    label="Partial / pending"
                    value={pending}
                    context="Payments requiring matching"
                />
                <MetricCard
                    label="Flagged anomalies"
                    value={flagged}
                    context="Payments requiring review"
                />
            </div>

            <Input
                label="Search payments"
                type="search"
                value={search}
                onChange={(event) => setSearch(event.target.value)}
                placeholder="Search invoice, reference, method, or status"
            />

            {filteredPayments.length === 0 ? (
                <EmptyState
                    title="No matching payments"
                    description="Record a payment or try another search term."
                />
            ) : (
                <DataTable headers={[
                    'Date',
                    'Invoice',
                    'Method',
                    'Reference',
                    'Amount',
                    'Status',
                    'Actions',
                ]}>
                    {filteredPayments.map((payment) => (
                        <tr key={payment.id}>
                            <td className="px-4 py-3">
                                {new Date(payment.paidAt).toLocaleDateString()}
                            </td>
                            <td className="px-4 py-3">
                                {payment.invoiceId ?? '—'}
                            </td>
                            <td className="px-4 py-3">
                                {payment.method.replaceAll('_', ' ')}
                            </td>
                            <td className="px-4 py-3">
                                {payment.reference}
                            </td>
                            <td className="px-4 py-3">
                                {money(Number(payment.amount))}
                            </td>
                            <td className="px-4 py-3">
                                <Badge
                                    status={statusStyle(payment.matchStatus)}
                                    label={payment.matchStatus}
                                />
                            </td>

                            <td className="px-4 py-3">
                                <div className="flex flex-wrap gap-2">
                                    <Button
                                        variant="secondary"
                                        onClick={() => void downloadReceipt(payment.id)}
                                    >
                                        Receipt
                                    </Button>

                                    <Button
                                        variant="secondary"
                                        onClick={() => {
                                            setError('')
                                            setMessage('')
                                            setRefundPayment(payment)
                                        }}
                                    >
                                        Record refund
                                    </Button>

                                    <Button
                                        variant="secondary"
                                        onClick={() => {
                                            setError('')
                                            setMessage('')
                                            setMatchingPayment(payment)
                                        }}
                                    >
                                        Match payment
                                    </Button>
                                </div>
                            </td>

                        </tr>
                    ))}
                </DataTable>
            )}

            <Dialog
                open={recordOpen}
                onOpenChange={setRecordOpen}
                title="Record payment"
                description="Enter the payment details for manual recording."
            >
                <form
                    className="space-y-4"
                    onSubmit={(event) => void recordPayment(event)}
                >
                    {error && <Feedback type="error" message={error} />}

                    <Input
                        label="Invoice ID (optional)"
                        type="number"
                        min="1"
                        value={invoiceId}
                        onChange={(event) => setInvoiceId(event.target.value)}
                    />

                    <Input
                        label="Client ID"
                        type="number"
                        min="1"
                        value={clientId}
                        onChange={(event) => setClientId(event.target.value)}
                        required
                    />

                    <Input
                        label="Amount"
                        type="number"
                        min="0.01"
                        step="0.01"
                        value={amount}
                        onChange={(event) => setAmount(event.target.value)}
                        required
                    />

                    <div className="flex flex-col gap-1.5">
                        <label htmlFor="payment-method" className="text-sm font-medium text-text">
                            Payment method
                        </label>
                        <select
                            id="payment-method"
                            className="h-[45px] px-3.5 rounded-input border border-border bg-surface text-sm"
                            value={method}
                            onChange={(event) => setMethod(event.target.value)}
                        >
                            <option value="CASH">Cash</option>
                            <option value="BANK_TRANSFER">Bank transfer</option>
                        </select>
                    </div>

                    <Input
                        label="Payment reference"
                        value={reference}
                        onChange={(event) => setReference(event.target.value)}
                        maxLength={255}
                        required
                    />

                    <Input
                        label="Payment date and time"
                        type="datetime-local"
                        value={paidAt}
                        onChange={(event) => setPaidAt(event.target.value)}
                        required
                    />

                    <div className="flex justify-end gap-3">
                        <Button
                            type="button"
                            variant="secondary"
                            onClick={() => setRecordOpen(false)}
                        >
                            Cancel
                        </Button>
                        <Button type="submit" isLoading={loading}>
                            Record payment
                        </Button>
                    </div>
                </form>
            </Dialog>


    {refundPayment && (
        <RefundDialog
            key={refundPayment.id}
            paymentId={refundPayment.id}
            paymentAmount={Number(refundPayment.amount)}
            organizationId={organizationId}
            onClose={() => setRefundPayment(null)}
            onSaved={() => {
                setRefundPayment(null)
                setMessage('Refund recorded successfully.')
                void loadPayments().catch((e) =>
                    setError(errorMessage(e))
                )
            }}
        />
    )}

    {matchingPayment && (
        <MatchingDialog
            key={matchingPayment.id}
            paymentId={matchingPayment.id}
            existingInvoiceId={matchingPayment.invoiceId}
            organizationId={organizationId}
            onClose={() => setMatchingPayment(null)}
            onSaved={() => {
                setMessage('Payment matching updated.')
                void loadPayments().catch((e) =>
                    setError(errorMessage(e))
                )
            }}
        />
    )}

</div>
)
}
