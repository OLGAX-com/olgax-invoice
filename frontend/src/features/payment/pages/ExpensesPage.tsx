/**
 * Expenses Page component/module.
 * This module has no dedicated props contract.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { Badge, Button, DataTable, Dialog, EmptyState, Feedback, Input, MetricCard, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../../billing/utils'
import { OcrReceiptModal } from '../components/OcrReceiptModal'
import type { Expense, ExpensePayload } from '../types'

const categories = ['Travel', 'Utilities', 'Software', 'Office Supplies', 'Meals', 'General']

const blankPayload: ExpensePayload = {
  vendor: '',
  amount: 0,
  expenseDate: new Date().toISOString().slice(0, 10),
  paid: true,
  category: 'General',
  receiptImageUrl: null,
  ocrRawText: null,
  ocrConfidenceScore: null,
  requiresManualCheck: false,
  reviewed: true,
  notes: null,
}

export function ExpensesPage() {
  const { user } = useAuth()
  const currency = user?.currency ?? 'USD'
  const [expenses, setExpenses] = useState<Expense[]>([])
  const [search, setSearch] = useState('')
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [isLoading, setIsLoading] = useState(false)
  const [ocrOpen, setOcrOpen] = useState(false)
  const [formOpen, setFormOpen] = useState(false)
  const [editingExpense, setEditingExpense] = useState<Expense | null>(null)
  const [pendingDelete, setPendingDelete] = useState<Expense | null>(null)
  const [form, setForm] = useState<ExpensePayload>(blankPayload)

  const loadExpenses = useCallback(async () => {
    const { data } = await api.get<Expense[]>('/expenses')
    setExpenses(data)
  }, [])

  useEffect(() => {
    api.get<Expense[]>('/expenses')
      .then(({ data }) => setExpenses(data))
      .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
  }, [])

  const filteredExpenses = useMemo(() => {
    const query = search.trim().toLowerCase()
    if (!query) return expenses
    return expenses.filter((expense) => (
      expense.vendor.toLowerCase().includes(query)
      || expense.category.toLowerCase().includes(query)
      || expense.expenseDate.includes(query)
    ))
  }, [expenses, search])

  const metrics = useMemo(() => {
    const current = new Date()
    const monthPrefix = `${current.getFullYear()}-${String(current.getMonth() + 1).padStart(2, '0')}`
    return {
      monthlyTotal: expenses
        .filter((expense) => expense.expenseDate.startsWith(monthPrefix))
        .reduce((sum, expense) => sum + Number(expense.amount), 0),
      pendingReview: expenses.filter((expense) => expense.requiresManualCheck).length,
      categorized: expenses.filter((expense) => expense.category !== 'General').length,
    }
  }, [expenses])

  const openNewExpense = () => {
    setEditingExpense(null)
    setForm({ ...blankPayload, expenseDate: new Date().toISOString().slice(0, 10) })
    setFormOpen(true)
    setError('')
  }

  const openEditExpense = (expense: Expense) => {
    setEditingExpense(expense)
    setForm({
      vendor: expense.vendor,
      amount: Number(expense.amount),
      expenseDate: expense.expenseDate,
      paid: expense.paidOn !== null,
      paidOn: expense.paidOn,
      category: expense.category,
      receiptImageUrl: expense.receiptImageUrl,
      ocrRawText: expense.ocrRawText,
      ocrConfidenceScore: expense.ocrConfidenceScore,
      requiresManualCheck: expense.requiresManualCheck,
      reviewed: !expense.requiresManualCheck,
      notes: expense.notes,
    })
    setFormOpen(true)
    setError('')
  }

  const saveExpense = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setMessage('')
    setIsLoading(true)
    try {
      if (editingExpense) {
        await api.put(`/expenses/${editingExpense.id}`, form)
        setMessage('Expense updated.')
      } else {
        await api.post('/expenses', form)
        setMessage('Expense added.')
      }
      await loadExpenses()
      setFormOpen(false)
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const deleteExpense = async () => {
    if (!pendingDelete) return
    setError('')
    setIsLoading(true)
    try {
      await api.delete(`/expenses/${pendingDelete.id}`)
      setExpenses((current) => current.filter((expense) => expense.id !== pendingDelete.id))
      setPendingDelete(null)
      setMessage('Expense deleted.')
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeading
        title="Expenses"
        subtitle="Track operating costs and review receipt data extracted with OCR."
        action={
          <div className="flex flex-wrap gap-2">
            <Button variant="secondary" onClick={() => setOcrOpen(true)}>Upload Receipt (OCR)</Button>
            <Button onClick={openNewExpense}>Add Manual Expense</Button>
          </div>
        }
      />
      {error && <Feedback type="error" message={error} />}
      {message && <Feedback type="success" message={message} />}
      <div className="grid gap-4 sm:grid-cols-3">
        <MetricCard label="Total monthly expenses" value={money(metrics.monthlyTotal, currency)} context="Expenses dated this month" />
        <MetricCard label="Pending OCR review" value={metrics.pendingReview} context="Receipts awaiting confirmation" />
        <MetricCard label="Categorized count" value={metrics.categorized} context="Assigned a specific expense category" />
      </div>
      <Input
        label="Search expenses"
        type="search"
        value={search}
        onChange={(event) => setSearch(event.target.value)}
        placeholder="Search vendor, category, or date"
      />
      {filteredExpenses.length === 0 ? (
        <EmptyState
          title={expenses.length === 0 ? 'No expenses recorded' : 'No matching expenses'}
          description={expenses.length === 0
            ? 'Add an expense manually or upload a receipt to extract its details.'
            : 'Try a different search term.'}
        />
      ) : (
        <DataTable headers={['Date', 'Vendor', 'Category', 'Amount', 'Approval', 'Payment', 'OCR review', 'Actions']}>
          {filteredExpenses.map((expense) => (
            <tr key={expense.id}>
              <td className="px-4 py-3">
                <div>{expense.expenseDate}</div>
                <div className="text-xs text-muted">{expense.paidOn ? `Paid ${expense.paidOn}` : 'Unpaid'}</div>
              </td>
              <td className="px-4 py-3 font-medium">{expense.vendor}</td>
              <td className="px-4 py-3"><Badge status="neutral" label={expense.category} /></td>
              <td className="px-4 py-3">{money(expense.amount, currency)}</td>
              <td className="px-4 py-3">
                <Badge
                  status={expense.approvalStatus === 'APPROVED' ? 'success' : expense.approvalStatus === 'REJECTED' ? 'error' : expense.approvalStatus === 'PENDING_APPROVAL' ? 'warning' : 'neutral'}
                  label={expense.approvalStatus?.replaceAll('_', ' ') ?? 'NOT REQUIRED'}
                />
              </td>
              <td className="px-4 py-3">
                <Badge status={expense.paymentStatus === 'PAID' ? 'success' : 'warning'} label={expense.paymentStatus ?? (expense.paidOn ? 'PAID' : 'UNPAID')} />
              </td>
              <td className="px-4 py-3">
                {expense.requiresManualCheck
                  ? <Badge status="warning" label="Manual check" />
                  : <Badge status="success" label="Confirmed" />}
              </td>
              <td className="px-4 py-3">
                <div className="flex gap-2">
                  <Button variant="secondary" onClick={() => openEditExpense(expense)}>Edit</Button>
                  <Button variant="destructive" onClick={() => setPendingDelete(expense)}>Delete</Button>
                </div>
              </td>
            </tr>
          ))}
        </DataTable>
      )}

      <OcrReceiptModal
        open={ocrOpen}
        onOpenChange={setOcrOpen}
        onSaved={() => {
          loadExpenses()
            .then(() => setMessage('OCR receipt saved as an expense.'))
            .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
        }}
      />

      <Dialog
        open={formOpen}
        onOpenChange={setFormOpen}
        title={editingExpense ? 'Edit expense' : 'Add manual expense'}
        description="Enter the expense details and choose whether it still needs manual review."
      >
        <form className="space-y-4" onSubmit={(event) => void saveExpense(event)}>
          {error && <Feedback type="error" message={error} />}
          <Input label="Vendor" value={form.vendor} onChange={(event) => setForm({ ...form, vendor: event.target.value })} required maxLength={200} />
          <Input label="Amount" type="number" min="0.01" step="0.01" value={form.amount || ''} onChange={(event) => setForm({ ...form, amount: Number(event.target.value) })} required />
          <Input label="Expense date" type="date" value={form.expenseDate} onChange={(event) => setForm({ ...form, expenseDate: event.target.value })} required />
          <Input label="Already paid" type="checkbox" className="!h-4 !w-4 accent-primary"
            checked={form.paid ?? true} onChange={(event) => setForm({ ...form, paid: event.target.checked })} />
          {form.paid && <Input label="Payment date" type="date" value={form.paidOn ?? ''}
            onChange={(event) => setForm({ ...form, paidOn: event.target.value || null })} />}
          <Input label="Category" list="manual-expense-categories" value={form.category} onChange={(event) => setForm({ ...form, category: event.target.value })} required />
          <datalist id="manual-expense-categories">{categories.map((category) => <option key={category} value={category} />)}</datalist>
          <Input label="Notes" value={form.notes ?? ''} onChange={(event) => setForm({ ...form, notes: event.target.value || null })} maxLength={10000} />
          {editingExpense?.requiresManualCheck && (
            <Input
              label="I reviewed and confirmed this expense"
              type="checkbox"
              checked={form.reviewed}
              className="!h-4 !w-4 accent-primary"
              onChange={(event) => setForm({ ...form, reviewed: event.target.checked })}
            />
          )}
          <div className="flex justify-end gap-3">
            <Button type="button" variant="secondary" onClick={() => setFormOpen(false)}>Cancel</Button>
            <Button type="submit" isLoading={isLoading}>{editingExpense ? 'Save changes' : 'Add expense'}</Button>
          </div>
        </form>
      </Dialog>

      <Dialog
        open={pendingDelete !== null}
        onOpenChange={(open) => { if (!open) setPendingDelete(null) }}
        title="Delete expense"
        description={pendingDelete ? `Delete the expense from ${pendingDelete.vendor}?` : ''}
      >
        <div className="flex justify-end gap-3">
          <Button variant="secondary" onClick={() => setPendingDelete(null)}>Cancel</Button>
          <Button variant="destructive" isLoading={isLoading} onClick={() => void deleteExpense()}>Delete expense</Button>
        </div>
      </Dialog>
    </div>
  )
}
