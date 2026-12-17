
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
import { OcrReceiptModal } from '../components/expense/OcrReceiptModal'

interface Expense {
    id: number
    organizationId: number
    vendor: string
    amount: number
    category: string
    expenseDate: string
    description: string | null
    receiptUrl: string | null
    ocrConfidence: number | null
    requiresManualCheck: boolean
}

const organizationId = 1

const categories = [
    'Travel',
    'Utilities',
    'Software',
    'Office Supplies',
    'Meals',
    'General',
]

const money = (amount: number) =>
    new Intl.NumberFormat('en-LK', {
        style: 'currency',
        currency: 'LKR',
    }).format(amount)

function today() {
    const date = new Date()
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

function errorMessage(error: unknown) {
    const e = error as {
        response?: { data?: { message?: string } }
        message?: string
    }

    return e.response?.data?.message
        || e.message
        || 'Request failed.'
}

export function ExpensesPage() {
    const [expenses, setExpenses] = useState<Expense[]>([])
    const [search, setSearch] = useState('')
    const [categoryFilter, setCategoryFilter] = useState('ALL')
    const [from, setFrom] = useState('')
    const [to, setTo] = useState('')

    const [formOpen, setFormOpen] = useState(false)
    const [ocrOpen, setOcrOpen] = useState(false)
    const [editing, setEditing] = useState<Expense | null>(null)
    const [deleting, setDeleting] = useState<Expense | null>(null)

    const [vendor, setVendor] = useState('')
    const [amount, setAmount] = useState('')
    const [category, setCategory] = useState('General')
    const [expenseDate, setExpenseDate] = useState(today())
    const [description, setDescription] = useState('')

    const [error, setError] = useState('')
    const [message, setMessage] = useState('')
    const [loading, setLoading] = useState(true)
    const [saving, setSaving] = useState(false)

    const loadExpenses = async () => {
        setLoading(true)

        try {
            const { data } = await api.get<Expense[]>(
                '/expenses',
                { params: { organizationId } }
            )

            setExpenses(data)
        } catch (e) {
            setError(errorMessage(e))
        } finally {
            setLoading(false)
        }
    }

    useEffect(() => {
        void loadExpenses()
    }, [])

    const filteredExpenses = expenses.filter((expense) => {
        const matchesSearch = [
            expense.vendor,
            expense.category,
            expense.description,
            expense.amount,
        ].join(' ').toLowerCase()
            .includes(search.trim().toLowerCase())

        const matchesCategory =
            categoryFilter === 'ALL'
            || expense.category.toLowerCase()
            === categoryFilter.toLowerCase()

        const matchesFrom =
            !from || expense.expenseDate >= from

        const matchesTo =
            !to || expense.expenseDate <= to

        return matchesSearch
            && matchesCategory
            && matchesFrom
            && matchesTo
    })

    const monthlyTotal = expenses
        .filter((expense) =>
            expense.expenseDate.startsWith(today().slice(0, 7))
        )
        .reduce(
            (sum, expense) => sum + Number(expense.amount),
            0
        )

    const filteredTotal = filteredExpenses.reduce(
        (sum, expense) => sum + Number(expense.amount),
        0
    )

    const categorizedCount = expenses.filter(
        (expense) => Boolean(expense.category?.trim())
    ).length

    const openAdd = () => {
        setEditing(null)
        setVendor('')
        setAmount('')
        setCategory('General')
        setExpenseDate(today())
        setDescription('')
        setError('')
        setMessage('')
        setFormOpen(true)
    }

    const openEdit = (expense: Expense) => {
        setEditing(expense)
        setVendor(expense.vendor)
        setAmount(String(expense.amount))
        setCategory(expense.category)
        setExpenseDate(expense.expenseDate)
        setDescription(expense.description ?? '')
        setError('')
        setMessage('')
        setFormOpen(true)
    }

    const saveExpense = async (
        event: FormEvent<HTMLFormElement>
    ) => {
        event.preventDefault()
        setError('')
        setMessage('')
        setSaving(true)

        const payload = {
            organizationId,
            vendor: vendor.trim(),
            amount: Number(amount),
            category,
            expenseDate,
            description: description.trim(),
        }

        try {
            if (editing) {
                await api.put(
                    `/expenses/${editing.id}`,
                    payload,
                    { params: { organizationId } }
                )

                setMessage('Expense updated successfully.')
            } else {
                await api.post('/expenses', payload)
                setMessage('Expense added successfully.')
            }

            setFormOpen(false)
            await loadExpenses()
        } catch (e) {
            setError(errorMessage(e))
        } finally {
            setSaving(false)
        }
    }

    const deleteExpense = async () => {
        if (!deleting) return

        setSaving(true)
        setError('')
        setMessage('')

        try {
            await api.delete(
                `/expenses/${deleting.id}`,
                { params: { organizationId } }
            )

            setDeleting(null)
            setMessage('Expense deleted successfully.')
            await loadExpenses()
        } catch (e) {
            setError(errorMessage(e))
        } finally {
            setSaving(false)
        }
    }

    return (
        <div className="space-y-6">

            <SectionHeading
                title="Expenses"
                subtitle="Track business expenses and manage expense records."
                action={
                    <SectionHeading
                        title="Expenses"
                        subtitle="Track business expenses and manage expense records."
                        action={
                            <div className="flex flex-wrap gap-2">

                                <Button
                                    variant="secondary"
                                    onClick={() => {
                                        setError('')
                                        setMessage('')
                                        setOcrOpen(true)
                                    }}
                                >
                                    Upload Receipt
                                </Button>

                                <Button onClick={openAdd}>
                                    Add Manual Expense
                                </Button>

                            </div>
                        }
                    />
                }
            />

            {error && (
                <Feedback type="error" message={error} />
            )}

            {message && (
                <Feedback type="success" message={message} />
            )}

            <div className="grid grid-cols-1 gap-4 lg:grid-cols-2 xl:grid-cols-3">

                <MetricCard
                    label="Monthly expenses"
                    value={money(monthlyTotal)}
                    context="Current calendar month"
                />

                <MetricCard
                    label="Filtered expenses"
                    value={money(filteredTotal)}
                    context="Total for selected filters"
                />

                <MetricCard
                    label="Categorized expenses"
                    value={categorizedCount}
                    context="Expense records with categories"
                />

            </div>

            <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">

                <Input
                    label="Search expenses"
                    type="search"
                    value={search}
                    onChange={(event) =>
                        setSearch(event.target.value)
                    }
                    placeholder="Vendor or description"
                />

                <div className="flex flex-col gap-1.5">
                    <label
                        htmlFor="category-filter"
                        className="text-sm font-medium"
                    >
                        Category
                    </label>

                    <select
                        id="category-filter"
                        value={categoryFilter}
                        onChange={(event) =>
                            setCategoryFilter(event.target.value)
                        }
                        className="h-[45px] px-3.5 rounded-input border border-border bg-surface text-sm"
                    >
                        <option value="ALL">All categories</option>

                        {categories.map((item) => (
                            <option key={item} value={item}>
                                {item}
                            </option>
                        ))}
                    </select>
                </div>

                <Input
                    label="From date"
                    type="date"
                    value={from}
                    max={to || undefined}
                    onChange={(event) =>
                        setFrom(event.target.value)
                    }
                />

                <Input
                    label="To date"
                    type="date"
                    value={to}
                    min={from || undefined}
                    onChange={(event) =>
                        setTo(event.target.value)
                    }
                />

            </div>

            <div className="flex flex-wrap gap-2">

                <Button
                    variant="secondary"
                    onClick={() => {
                        setSearch('')
                        setCategoryFilter('ALL')
                        setFrom('')
                        setTo('')
                    }}
                >
                    Clear filters
                </Button>

                <Button
                    variant="secondary"
                    isLoading={loading}
                    onClick={() => {
                        setError('')
                        void loadExpenses()
                    }}
                >
                    Refresh
                </Button>

            </div>

            {loading ? (
                <p className="text-sm text-muted py-6">
                    Loading expenses...
                </p>
            ) : filteredExpenses.length === 0 ? (
                <EmptyState
                    title="No matching expenses"
                    description="Add an expense or change the selected filters."
                />
            ) : (

                <DataTable
                    headers={[
                        'Date',
                        'Vendor',
                        'Category',
                        'Amount',
                        'Description',
                        'Source',
                        'Actions',
                    ]}
                >

                    {filteredExpenses.map((expense) => (

                        <tr key={expense.id}>

                            <td className="px-4 py-3 whitespace-nowrap">
                                {expense.expenseDate}
                            </td>

                            <td className="px-4 py-3 font-medium">
                                {expense.vendor}
                            </td>

                            <td className="px-4 py-3">
                                {expense.category}
                            </td>

                            <td className="px-4 py-3 whitespace-nowrap">
                                {money(Number(expense.amount))}
                            </td>

                            <td className="px-4 py-3">
                                {expense.description || '—'}
                            </td>

                            <td className="px-4 py-3">
                                <Badge
                                    status={
                                        expense.requiresManualCheck
                                            ? 'warning'
                                            : 'success'
                                    }
                                    label={
                                        expense.requiresManualCheck
                                            ? 'Check required'
                                            : expense.receiptUrl
                                                ? 'Receipt'
                                                : 'Manual'
                                    }
                                />
                            </td>

                            <td className="px-4 py-3">

                                <div className="flex flex-wrap gap-2">

                                    <Button
                                        variant="secondary"
                                        onClick={() => openEdit(expense)}
                                    >
                                        Edit
                                    </Button>

                                    <Button
                                        variant="secondary"
                                        onClick={() => {
                                            setError('')
                                            setMessage('')
                                            setDeleting(expense)
                                        }}
                                    >
                                        Delete
                                    </Button>

                                </div>

                            </td>

                        </tr>

                    ))}

                </DataTable>

            )}

            <Dialog
                open={formOpen}
                onOpenChange={(open) => {
                    if (!saving) setFormOpen(open)
                }}
                title={
                    editing ? 'Edit expense' : 'Add manual expense'
                }
                description="Enter the business expense details."
            >

                <form
                    className="space-y-4"
                    onSubmit={saveExpense}
                >

                    {error && (
                        <Feedback type="error" message={error} />
                    )}

                    <Input
                        label="Vendor"
                        value={vendor}
                        maxLength={255}
                        onChange={(event) =>
                            setVendor(event.target.value)
                        }
                        required
                    />

                    <Input
                        label="Amount (LKR)"
                        type="number"
                        min="0.01"
                        step="0.01"
                        value={amount}
                        onChange={(event) =>
                            setAmount(event.target.value)
                        }
                        required
                    />

                    <div className="flex flex-col gap-1.5">

                        <label
                            htmlFor="expense-category"
                            className="text-sm font-medium"
                        >
                            Category
                        </label>

                        <select
                            id="expense-category"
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

                    <Input
                        label="Expense date"
                        type="date"
                        value={expenseDate}
                        max={today()}
                        onChange={(event) =>
                            setExpenseDate(event.target.value)
                        }
                        required
                    />

                    <div className="flex flex-col gap-1.5">

                        <label
                            htmlFor="expense-description"
                            className="text-sm font-medium"
                        >
                            Description
                        </label>

                        <textarea
                            id="expense-description"
                            value={description}
                            maxLength={1000}
                            rows={3}
                            onChange={(event) =>
                                setDescription(event.target.value)
                            }
                            className="rounded-input border border-border bg-surface p-3 text-sm"
                        />

                    </div>

                    <div className="flex justify-end gap-3">

                        <Button
                            type="button"
                            variant="secondary"
                            disabled={saving}
                            onClick={() => setFormOpen(false)}
                        >
                            Cancel
                        </Button>

                        <Button
                            type="submit"
                            isLoading={saving}
                        >
                            {editing ? 'Save changes' : 'Add expense'}
                        </Button>

                    </div>

                </form>

            </Dialog>

            <Dialog
                open={deleting !== null}
                onOpenChange={(open) => {
                    if (!open && !saving) setDeleting(null)
                }}
                title="Delete expense"
                description="This action cannot be undone."
            >

                {deleting && (

                    <div className="space-y-4">

                        {error && (
                            <Feedback type="error" message={error} />
                        )}

                        <p className="text-sm">
                            Delete the expense from{' '}
                            <strong>{deleting.vendor}</strong>
                            {' '}for{' '}
                            <strong>{money(deleting.amount)}</strong>?
                        </p>

                        <div className="flex justify-end gap-3">

                            <Button
                                variant="secondary"
                                disabled={saving}
                                onClick={() => setDeleting(null)}
                            >
                                Cancel
                            </Button>

                            <Button
                                isLoading={saving}
                                onClick={() => void deleteExpense()}
                            >
                                Confirm delete
                            </Button>

                        </div>

                    </div>

                )}

            </Dialog>

            {ocrOpen && (
                <OcrReceiptModal
                    organizationId={organizationId}
                    onClose={() => setOcrOpen(false)}
                    onSaved={() => {
                        setOcrOpen(false)
                        setError('')
                        setMessage(
                            'Receipt reviewed and expense saved successfully.'
                        )
                        void loadExpenses()
                    }}
                />
            )}

        </div>
    )
}