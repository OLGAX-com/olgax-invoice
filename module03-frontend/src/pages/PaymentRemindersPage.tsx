
import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';

import {
    SectionHeading,
    MetricCard,
    Button,
    Input,
    Dialog,
    DataTable,
    Badge,
    Feedback,
    EmptyState,
} from '../components/ui';

import api from '../lib/axios';

interface PaymentReminder {
    id: number;
    organizationId: number;
    invoiceId: number;
    clientId: number;
    outstandingAmount: number;
    scheduledAt: string;
    status: 'PENDING' | 'GENERATED' | 'CANCELLED';
    message: string | null;
    generatedAt: string | null;
    createdAt: string;
}

const organizationId = 1;

const money = (amount: number) =>
    new Intl.NumberFormat('en-LK', {
        style: 'currency',
        currency: 'LKR',
    }).format(amount);

const formatDate = (value: string | null) =>
    value ? new Date(value).toLocaleString() : '—';

function errorMessage(error: unknown, fallback: string) {
    const e = error as {
        response?: { data?: { message?: string } };
    };

    return e.response?.data?.message || fallback;
}

export default function PaymentRemindersPage() {
    const [reminders, setReminders] = useState<PaymentReminder[]>([]);
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [cancelling, setCancelling] = useState<number | null>(null);

    const [error, setError] = useState('');
    const [formError, setFormError] = useState('');
    const [success, setSuccess] = useState('');

    const [open, setOpen] = useState(false);
    const [selected, setSelected] =
        useState<PaymentReminder | null>(null);

    const [search, setSearch] = useState('');
    const [statusFilter, setStatusFilter] = useState('ALL');

    const [invoiceId, setInvoiceId] = useState('');
    const [clientId, setClientId] = useState('');
    const [amount, setAmount] = useState('');
    const [scheduledAt, setScheduledAt] = useState('');

    async function loadReminders() {
        try {
            const response = await api.get('/payment-reminders', {
                params: { organizationId },
            });

            setReminders(response.data);
            setError('');
        } catch (error) {
            setError(errorMessage(error, 'Unable to load reminders.'));
        } finally {
            setLoading(false);
        }
    }

    useEffect(() => {
        void loadReminders();

        const timer = window.setInterval(() => {
            void loadReminders();
        }, 15000);

        return () => window.clearInterval(timer);
    }, []);

    function openCreateDialog() {
        setInvoiceId('');
        setClientId('');
        setAmount('');
        setScheduledAt('');
        setFormError('');
        setSuccess('');
        setOpen(true);
    }

    async function createReminder(event: FormEvent<HTMLFormElement>) {
        event.preventDefault();
        setFormError('');

        if (
            !Number.isInteger(Number(invoiceId)) ||
            Number(invoiceId) <= 0 ||
            !Number.isInteger(Number(clientId)) ||
            Number(clientId) <= 0
        ) {
            setFormError('Enter valid invoice and client IDs.');
            return;
        }

        if (!Number.isFinite(Number(amount)) || Number(amount) <= 0) {
            setFormError('Enter a valid outstanding amount.');
            return;
        }

        if (
            !scheduledAt ||
            new Date(scheduledAt).getTime() <= Date.now()
        ) {
            setFormError('Select a future date and time.');
            return;
        }

        setSaving(true);

        try {
            await api.post('/payment-reminders', {
                organizationId,
                invoiceId: Number(invoiceId),
                clientId: Number(clientId),
                outstandingAmount: Number(amount),
                scheduledAt:
                    scheduledAt.length === 16
                        ? `${scheduledAt}:00`
                        : scheduledAt,
            });

            setOpen(false);
            setSuccess('Payment reminder scheduled successfully.');
            await loadReminders();
        } catch (error) {
            setFormError(errorMessage(error, 'Unable to create reminder.'));
        } finally {
            setSaving(false);
        }
    }

    async function cancelReminder(id: number) {
        if (!window.confirm('Cancel this payment reminder?')) {
            return;
        }

        setCancelling(id);
        setError('');
        setSuccess('');

        try {
            await api.put(
                `/payment-reminders/${id}/cancel`,
                null,
                { params: { organizationId } },
            );

            setSuccess('Payment reminder cancelled.');
            await loadReminders();
        } catch (error) {
            setError(errorMessage(error, 'Unable to cancel reminder.'));
        } finally {
            setCancelling(null);
        }
    }

    const pending = reminders.filter(
        (item) => item.status === 'PENDING',
    ).length;

    const generated = reminders.filter(
        (item) => item.status === 'GENERATED',
    ).length;

    const cancelled = reminders.filter(
        (item) => item.status === 'CANCELLED',
    ).length;

    const filtered = reminders.filter((item) => {
        const matchesStatus =
            statusFilter === 'ALL' || item.status === statusFilter;

        const text = [
            item.id,
            item.invoiceId,
            item.clientId,
            item.status,
            item.message || '',
        ]
            .join(' ')
            .toLowerCase();

        return matchesStatus && text.includes(search.toLowerCase());
    });

    return (
        <div className="space-y-6">
            <SectionHeading
                title="Payment Reminders"
                subtitle="Schedule and manage outstanding payment reminders."
                action={
                    <Button onClick={openCreateDialog}>
                        + Schedule Reminder
                    </Button>
                }
            />

            {error && <Feedback type="error" message={error} />}
            {success && <Feedback type="success" message={success} />}

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
                <MetricCard
                    label="Total Reminders"
                    value={reminders.length}
                    context="All scheduled records"
                />

                <MetricCard
                    label="Pending"
                    value={pending}
                    context="Awaiting scheduled time"
                />

                <MetricCard
                    label="Generated"
                    value={generated}
                    context="Messages generated"
                />

                <MetricCard
                    label="Cancelled"
                    value={cancelled}
                    context="Cancelled reminders"
                />
            </div>

            <div className="rounded-xl border border-border p-4 text-sm">
                Reminder messages are generated automatically at the
                scheduled time. Email and WhatsApp delivery are not
                connected in this local module.
            </div>

            <div className="flex flex-wrap items-end gap-3">
                <div className="flex-1 min-w-[200px]">
                    <Input
                        label="Search"
                        placeholder="Invoice, client or reminder ID"
                        value={search}
                        onChange={(e) => setSearch(e.target.value)}
                    />
                </div>

                <div className="space-y-1">
                    <label className="text-sm">Status</label>

                    <select
                        className="block rounded-lg border border-border bg-transparent px-3 py-2"
                        value={statusFilter}
                        onChange={(e) => setStatusFilter(e.target.value)}
                    >
                        <option value="ALL">All statuses</option>
                        <option value="PENDING">Pending</option>
                        <option value="GENERATED">Generated</option>
                        <option value="CANCELLED">Cancelled</option>
                    </select>
                </div>

                <Button
                    variant="secondary"
                    onClick={() => void loadReminders()}
                >
                    Refresh
                </Button>
            </div>

            {loading ? (
                <p>Loading reminders...</p>
            ) : filtered.length === 0 ? (
                <EmptyState
                    title="No reminders found"
                    description="Schedule a reminder for an outstanding invoice."
                />
            ) : (
                <DataTable
                    headers={[
                        'ID',
                        'Invoice',
                        'Client',
                        'Outstanding',
                        'Scheduled At',
                        'Status',
                        'Actions',
                    ]}
                >
                    {filtered.map((item) => (
                        <tr key={item.id}>
                            <td className="px-4 py-3">#{item.id}</td>

                            <td className="px-4 py-3">#{item.invoiceId}</td>

                            <td className="px-4 py-3">#{item.clientId}</td>

                            <td className="px-4 py-3">
                                {money(item.outstandingAmount)}
                            </td>

                            <td className="px-4 py-3">
                                {formatDate(item.scheduledAt)}
                            </td>

                            <td className="px-4 py-3">
                                <Badge
                                    label={item.status}
                                    status={
                                        item.status === 'GENERATED'
                                            ? 'success'
                                            : item.status === 'CANCELLED'
                                                ? 'error'
                                                : 'warning'
                                    }
                                />
                            </td>

                            <td className="px-4 py-3">
                                <div className="flex flex-wrap gap-2">
                                    <Button
                                        variant="secondary"
                                        onClick={() => setSelected(item)}
                                    >
                                        View
                                    </Button>

                                    {item.status === 'PENDING' && (
                                        <Button
                                            variant="secondary"
                                            disabled={cancelling === item.id}
                                            onClick={() => void cancelReminder(item.id)}
                                        >
                                            Cancel
                                        </Button>
                                    )}
                                </div>
                            </td>
                        </tr>
                    ))}
                </DataTable>
            )}

            <Dialog
                open={open}
                onOpenChange={setOpen}
                title="Schedule Payment Reminder"
                description="Create a reminder for an outstanding invoice."
            >
                <form
                    onSubmit={createReminder}
                    className="space-y-4 max-h-[65vh] overflow-y-auto pr-2"
                >
                    {formError && (
                        <Feedback type="error" message={formError} />
                    )}

                    <Input
                        label="Invoice ID"
                        type="number"
                        min="1"
                        step="1"
                        value={invoiceId}
                        onChange={(e) => setInvoiceId(e.target.value)}
                        required
                    />

                    <Input
                        label="Client ID"
                        type="number"
                        min="1"
                        step="1"
                        value={clientId}
                        onChange={(e) => setClientId(e.target.value)}
                        required
                    />

                    <Input
                        label="Outstanding Amount (LKR)"
                        type="number"
                        min="0.01"
                        step="0.01"
                        value={amount}
                        onChange={(e) => setAmount(e.target.value)}
                        required
                    />

                    <Input
                        label="Scheduled Date and Time"
                        type="datetime-local"
                        value={scheduledAt}
                        onChange={(e) => setScheduledAt(e.target.value)}
                        required
                    />

                    <div className="flex justify-end gap-2">
                        <Button
                            type="button"
                            variant="secondary"
                            onClick={() => setOpen(false)}
                        >
                            Close
                        </Button>

                        <Button type="submit" disabled={saving}>
                            {saving ? 'Scheduling...' : 'Schedule Reminder'}
                        </Button>
                    </div>
                </form>
            </Dialog>

            {selected && (
                <Dialog
                    open={true}
                    onOpenChange={(value) => {
                        if (!value) setSelected(null);
                    }}
                    title={`Reminder #${selected.id}`}
                    description="Payment reminder details"
                >
                    <div className="space-y-4 max-h-[65vh] overflow-y-auto">
                        <p>Invoice: #{selected.invoiceId}</p>
                        <p>Client: #{selected.clientId}</p>
                        <p>Outstanding: {money(selected.outstandingAmount)}</p>
                        <p>Scheduled: {formatDate(selected.scheduledAt)}</p>
                        <p>Status: {selected.status}</p>
                        <p>Generated: {formatDate(selected.generatedAt)}</p>

                        <div className="rounded-lg border border-border p-4">
                            <p className="font-semibold mb-2">Reminder Message</p>

                            <p>
                                {selected.message ||
                                    'No reminder message has been generated yet.'}
                            </p>
                        </div>

                        <Button
                            variant="secondary"
                            onClick={() => setSelected(null)}
                        >
                            Close
                        </Button>
                    </div>
                </Dialog>
            )}
        </div>
    );
}
