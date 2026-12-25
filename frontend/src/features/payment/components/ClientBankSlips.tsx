import {
    useCallback,
    useEffect,
    useState,
    type FormEvent,
} from 'react'

import {
    Badge,
    Button,
    DataTable,
    EmptyState,
    Feedback,
} from '../../../components/ui'

import api from '../../../lib/axios'
import { billingErrorMessage } from '../../billing/utils'
import type { PortalInvoice } from '../../intelligence/types'
import type { BankSlip } from '../bankSlipTypes'

interface Props {
    invoices: PortalInvoice[]
}

export function ClientBankSlips({ invoices }: Props) {
    const [slips, setSlips] = useState<BankSlip[]>([])
    const [invoiceId, setInvoiceId] = useState('')
    const [file, setFile] = useState<File | null>(null)
    const [fileKey, setFileKey] = useState(0)
    const [loading, setLoading] = useState(false)
    const [error, setError] = useState('')
    const [message, setMessage] = useState('')

    const payableInvoices = invoices.filter(
        (invoice) =>
            invoice.amountDue > 0 &&
            ['SENT', 'PARTIALLY_PAID', 'OVERDUE']
                .includes(invoice.status)
    )

    const loadSlips = useCallback(async () => {
        const { data } = await api.get<BankSlip[]>(
            '/bank-slips/my'
        )
        setSlips(data)
    }, [])

    useEffect(() => {
        void loadSlips().catch((err: unknown) =>
            setError(billingErrorMessage(err))
        )
    }, [loadSlips])

    const uploadSlip = async (
        event: FormEvent<HTMLFormElement>
    ) => {
        event.preventDefault()
        setError('')
        setMessage('')

        if (!file || !invoiceId) {
            setError('Select an invoice and bank slip image.')
            return
        }

        if (!['image/jpeg', 'image/png'].includes(file.type)) {
            setError('Only JPEG and PNG images are allowed.')
            return
        }

        if (file.size > 5 * 1024 * 1024) {
            setError('Image size must not exceed 5 MB.')
            return
        }

        const formData = new FormData()
        formData.append('invoiceId', invoiceId)
        formData.append('file', file)

        setLoading(true)

        try {
            await api.post<BankSlip>(
                '/bank-slips/upload',
                formData
            )

            setMessage(
                'Bank slip uploaded. Awaiting administrator verification.'
            )

            setInvoiceId('')
            setFile(null)
            setFileKey((value) => value + 1)

            await loadSlips()
        } catch (err: unknown) {
            setError(billingErrorMessage(err))
        } finally {
            setLoading(false)
        }
    }

    return (
        <section className="space-y-4 rounded-xl border border-border bg-surface p-5">

            <div>
                <h2 className="font-semibold text-text">
                    Bank Transfer Payments
                </h2>

                <p className="mt-1 text-sm text-muted">
                    Upload your bank transfer receipt for
                    administrator verification.
                </p>
            </div>

            {error && (
                <Feedback type="error" message={error} />
            )}

            {message && (
                <Feedback type="success" message={message} />
            )}

            {payableInvoices.length > 0 ? (
                <form
                    className="space-y-4"
                    onSubmit={(event) => void uploadSlip(event)}
                >
                    <label className="flex flex-col gap-2 text-sm">
                        Select invoice

                        <select
                            value={invoiceId}
                            onChange={(event) =>
                                setInvoiceId(event.target.value)
                            }
                            className="h-11 rounded-input border border-border bg-surface px-3"
                            required
                        >
                            <option value="">
                                Choose an invoice
                            </option>

                            {payableInvoices.map((invoice) => (
                                <option
                                    key={invoice.id}
                                    value={invoice.id}
                                >
                                    {invoice.invoiceNumber}
                                    {' - Balance: '}
                                    {invoice.currency ?? ''}
                                    {' '}
                                    {invoice.amountDue.toFixed(2)}
                                </option>
                            ))}
                        </select>
                    </label>

                    <label className="flex flex-col gap-2 text-sm">
                        Bank slip image

                        <input
                            key={fileKey}
                            type="file"
                            accept="image/jpeg,image/png"
                            onChange={(event) =>
                                setFile(event.target.files?.[0] ?? null)
                            }
                            className="rounded-input border border-border p-3"
                            required
                        />

                        <span className="text-xs text-muted">
              JPEG or PNG. Maximum size: 5 MB.
            </span>
                    </label>

                    <Button type="submit" isLoading={loading}>
                        Upload Bank Slip
                    </Button>
                </form>
            ) : (
                <p className="text-sm text-muted">
                    No outstanding invoices available for payment.
                </p>
            )}

            <div className="flex items-center justify-between">
                <h3 className="font-semibold text-text">
                    Uploaded Bank Slips
                </h3>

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

            {slips.length === 0 ? (
                <EmptyState
                    title="No bank slips uploaded"
                    description="Your uploaded bank slips will appear here."
                />
            ) : (
                <DataTable
                    headers={[
                        'Invoice',
                        'File',
                        'Uploaded',
                        'Status',
                        'Review note',
                    ]}
                >
                    {slips.map((slip) => (
                        <tr key={slip.id}>

                            <td className="px-4 py-3">
                                {invoices.find(
                                    (invoice) =>
                                        invoice.id === slip.invoiceId
                                )?.invoiceNumber ?? `#${slip.invoiceId}`}
                            </td>

                            <td className="px-4 py-3">
                                {slip.originalFilename}
                            </td>

                            <td className="px-4 py-3">
                                {new Date(
                                    slip.uploadedAt
                                ).toLocaleDateString()}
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
                                {slip.reviewNote ?? 'Awaiting review'}
                            </td>

                        </tr>
                    ))}
                </DataTable>
            )}
        </section>
    )
}