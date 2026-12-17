
import { useEffect, useState } from 'react'
import {
    Badge,
    Button,
    DataTable,
    EmptyState,
    Feedback,
    Input,
    MetricCard,
    SectionHeading,
} from '../components/ui'
import api from '../lib/axios'

interface PaymentAnomaly {
    paymentId: number
    invoiceId: number | null
    amount: number
    reference: string | null
    anomalyType: string
    severity: string
    description: string
}

const organizationId = 1

const money = (amount: number) =>
    new Intl.NumberFormat('en-LK', {
        style: 'currency',
        currency: 'LKR',
    }).format(amount)

function severityStyle(severity: string) {
    if (severity === 'HIGH') return 'error' as const
    return 'warning' as const
}

function anomalyLabel(type: string) {
    switch (type) {
        case 'DUPLICATE_REFERENCE':
            return 'Duplicate reference'
        case 'UNLINKED_PAYMENT':
            return 'Unlinked payment'
        case 'UNVERIFIED_PAYMENT':
            return 'Unverified payment'
        default:
            return type.replaceAll('_', ' ')
    }
}

export function PaymentAnomaliesPage() {
    const [anomalies, setAnomalies] = useState<PaymentAnomaly[]>([])
    const [search, setSearch] = useState('')
    const [severity, setSeverity] = useState('ALL')
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState('')

    const loadAnomalies = async () => {
        setLoading(true)
        setError('')

        try {
            const { data } = await api.get<PaymentAnomaly[]>(
                '/payments/anomalies',
                { params: { organizationId } }
            )

            setAnomalies(data)
        } catch (error: unknown) {
            const e = error as {
                response?: { data?: { message?: string } }
            }

            setError(
                e.response?.data?.message ||
                'Unable to load payment anomalies.'
            )
        } finally {
            setLoading(false)
        }
    }

    useEffect(() => {
        void loadAnomalies()
    }, [])

    const highCount = anomalies.filter(
        (item) => item.severity === 'HIGH'
    ).length

    const mediumCount = anomalies.filter(
        (item) => item.severity === 'MEDIUM'
    ).length

    const lowCount = anomalies.filter(
        (item) => item.severity === 'LOW'
    ).length

    const filteredAnomalies = anomalies.filter((item) => {
        const matchesSeverity =
            severity === 'ALL' || item.severity === severity

        const matchesSearch = [
            item.paymentId,
            item.invoiceId,
            item.reference,
            item.anomalyType,
            anomalyLabel(item.anomalyType),
            item.severity,
            item.description,
        ]
            .join(' ')
            .toLowerCase()
            .includes(search.trim().toLowerCase())

        return matchesSeverity && matchesSearch
    })

    return (
        <div className="space-y-6">

            <SectionHeading
                title="Payment anomalies"
                subtitle="Identify duplicate references, unlinked payments and payments requiring verification."
                action={
                    <Button
                        variant="secondary"
                        isLoading={loading}
                        onClick={() => void loadAnomalies()}
                    >
                        Refresh
                    </Button>
                }
            />

            {error && (
                <Feedback type="error" message={error} />
            )}

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">

                <MetricCard
                    label="Total anomalies"
                    value={anomalies.length}
                    context="Detected payment issues"
                />

                <MetricCard
                    label="High severity"
                    value={highCount}
                    context="Duplicate references"
                />

                <MetricCard
                    label="Medium severity"
                    value={mediumCount}
                    context="Unlinked payments"
                />

                <MetricCard
                    label="Low severity"
                    value={lowCount}
                    context="Requires verification"
                />

            </div>

            <div className="grid gap-4 lg:grid-cols-2">

                <Input
                    label="Search anomalies"
                    type="search"
                    value={search}
                    onChange={(event) =>
                        setSearch(event.target.value)
                    }
                    placeholder="Search payment, invoice or reference"
                />

                <div className="flex flex-col gap-1.5">

                    <label
                        htmlFor="severity"
                        className="text-sm font-medium text-text"
                    >
                        Severity
                    </label>

                    <select
                        id="severity"
                        value={severity}
                        onChange={(event) =>
                            setSeverity(event.target.value)
                        }
                        className="h-[45px] px-3.5 rounded-input border border-border bg-surface text-sm"
                    >
                        <option value="ALL">All severities</option>
                        <option value="HIGH">High</option>
                        <option value="MEDIUM">Medium</option>
                        <option value="LOW">Low</option>
                    </select>

                </div>

            </div>

            {loading ? (
                <p className="py-6 text-sm text-muted">
                    Loading payment anomalies...
                </p>
            ) : error ? (
                <EmptyState
                    title="Unable to load anomalies"
                    description="Check the backend connection and click Refresh."
                />
            ) : filteredAnomalies.length === 0 ? (
                <EmptyState
                    title="No matching anomalies"
                    description="No payment anomalies match the selected filters."
                />
            ) : (

                <DataTable
                    headers={[
                        'Payment',
                        'Invoice',
                        'Reference',
                        'Amount',
                        'Anomaly type',
                        'Severity',
                        'Description',
                    ]}
                >

                    {filteredAnomalies.map((item) => (

                        <tr key={`${item.paymentId}-${item.anomalyType}`}>

                            <td className="px-4 py-3">
                                #{item.paymentId}
                            </td>

                            <td className="px-4 py-3">
                                {item.invoiceId ?? 'Not linked'}
                            </td>

                            <td className="px-4 py-3">
                                {item.reference ?? '—'}
                            </td>

                            <td className="px-4 py-3 whitespace-nowrap">
                                {money(Number(item.amount))}
                            </td>

                            <td className="px-4 py-3 font-medium">
                                {anomalyLabel(item.anomalyType)}
                            </td>

                            <td className="px-4 py-3">
                                <Badge
                                    status={severityStyle(item.severity)}
                                    label={item.severity}
                                />
                            </td>

                            <td className="px-4 py-3">
                                {item.description}
                            </td>

                        </tr>

                    ))}

                </DataTable>

            )}

            <p className="text-xs text-muted">
                A payment may have more than one anomaly.
                Review payment records from the Payments page.
            </p>

        </div>
    )
}
