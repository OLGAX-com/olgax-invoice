
import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import {
  Badge,
  Button,
  EmptyState,
  Feedback,
  Input,
  SectionHeading,
} from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../../billing/utils'
import type {
  NotificationCenter,
  NotificationAlert,
  ReminderRule,
} from '../types'

const defaultRule: ReminderRule = {
  daysBeforeDue: 3,
  firstOverdueAfterDays: 1,
  repeatEveryDays: 7,
  minimumBalance: 0.01,
  enabled: false,
}

type StatusFilter = 'ALL' | 'UNREAD' | 'READ'

function notificationStyle(
  type: NotificationAlert['type'],
): 'success' | 'warning' | 'error' | 'neutral' {
  if (type === 'SECURITY_ALERT' || type === 'ANOMALY_ALERT') return 'warning'
  if (type === 'PAYMENT_REMINDER') return 'error'
  if (type === 'PAYMENT_CONFIRMED') return 'success'
  return 'neutral'
}

function notificationLabel(type: NotificationAlert['type']) {
  return type.replaceAll('_', ' ')
}

function NotificationIcon({ type }: { type: NotificationAlert['type'] }) {
  const iconClass = 'h-5 w-5'

  if (type === 'PAYMENT_REMINDER') {
    return (
      <svg className={iconClass} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7">
        <rect x="3" y="5" width="18" height="14" rx="2" />
        <path d="M3 10h18M7 15h3" strokeLinecap="round" />
      </svg>
    )
  }

  if (type === 'PAYMENT_CONFIRMED') {
    return (
      <svg className={iconClass} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7">
        <circle cx="12" cy="12" r="9" />
        <path d="m8 12 2.5 2.5L16 9" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
    )
  }

  if (type === 'SECURITY_ALERT') {
    return (
      <svg className={iconClass} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7">
        <path d="M12 3 20 6v5c0 5-3.4 8.5-8 10-4.6-1.5-8-5-8-10V6l8-3Z" strokeLinejoin="round" />
        <path d="M12 8v4m0 3h.01" strokeLinecap="round" />
      </svg>
    )
  }

  if (type === 'ANOMALY_ALERT') {
    return (
      <svg className={iconClass} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7">
        <path d="M12 3 2.8 19h18.4L12 3Z" strokeLinejoin="round" />
        <path d="M12 9v4m0 3h.01" strokeLinecap="round" />
      </svg>
    )
  }

  return (
    <svg className={iconClass} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7">
      <path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9ZM10 21h4" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}

function SummaryCard({
  title,
  value,
  description,
  icon,
  tone,
}: {
  title: string
  value: number
  description: string
  icon: 'total' | 'unread' | 'read'
  tone: 'blue' | 'amber' | 'teal'
}) {
  const tones = {
    blue: {
      icon: 'bg-blue-50 text-blue-600',
      number: 'text-[#172B4D]',
      line: 'bg-blue-500',
    },
    amber: {
      icon: 'bg-amber-50 text-amber-600',
      number: 'text-amber-700',
      line: 'bg-amber-500',
    },
    teal: {
      icon: 'bg-teal-50 text-teal-700',
      number: 'text-[#172B4D]',
      line: 'bg-teal-600',
    },
  }

  const icons = {
    total: (
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-5 w-5">
        <path d="M8 4h8l4 4v12H4V4h4Z" strokeLinejoin="round" />
        <path d="M8 11h8M8 15h8" strokeLinecap="round" />
      </svg>
    ),
    unread: (
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-5 w-5">
        <path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9ZM10 21h4" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
    ),
    read: (
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-5 w-5">
        <path d="m5 12 4 4L19 6" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
    ),
  }

  return (
    <article className="relative overflow-hidden rounded-2xl border border-[#E2E8F0] bg-white p-5 shadow-sm transition duration-200 hover:-translate-y-0.5 hover:shadow-md">
      <div className={`absolute inset-x-0 top-0 h-1 ${tones[tone].line}`} />
      <div className="flex items-start justify-between gap-3">
        <div>
          <p className="text-sm font-medium text-[#64748B]">{title}</p>
          <p className={`mt-3 text-3xl font-bold tracking-tight ${tones[tone].number}`}>
            {value}
          </p>
          <p className="mt-1.5 text-xs text-[#94A3B8]">{description}</p>
        </div>
        <div className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-xl ${tones[tone].icon}`}>
          {icons[icon]}
        </div>
      </div>
    </article>
  )
}

export function NotificationsPage() {
  const { user } = useAuth()
  const currency = user?.currency ?? 'USD'
  const canEditRules = user?.role === 'ADMIN' || user?.role === 'MANAGER'

  const [center, setCenter] = useState<NotificationCenter | null>(null)
  const [rule, setRule] = useState<ReminderRule>(defaultRule)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [saving, setSaving] = useState(false)
  const [loading, setLoading] = useState(true)
  const [markingId, setMarkingId] = useState<number | null>(null)
  const [markingAll, setMarkingAll] = useState(false)
  const [downloadingInvoiceId, setDownloadingInvoiceId] = useState<number | null>(null)
  const [downloadingReceiptId, setDownloadingReceiptId] = useState<number | null>(null)
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL')
  const [typeFilter, setTypeFilter] = useState('ALL')

  const load = useCallback(async () => {
    const requests: [
      Promise<{ data: NotificationCenter }>,
      Promise<{ data: ReminderRule }> | null,
    ] = [
      api.get<NotificationCenter>('/notifications'),
      canEditRules
        ? api.get<ReminderRule>('/notifications/reminders/rules')
        : null,
    ]

    const [alertsResponse, ruleResponse] = await Promise.all(
      requests.map((request) => request ?? Promise.resolve(null)),
    ) as [
      { data: NotificationCenter },
      { data: ReminderRule } | null,
    ]

    setCenter(alertsResponse.data)

    if (ruleResponse) {
      setRule(ruleResponse.data)
    }
  }, [canEditRules])

  useEffect(() => {
    let active = true

    const refresh = async () => {
      try {
        await load()
      } catch (requestError: unknown) {
        if (active) setError(billingErrorMessage(requestError))
      } finally {
        if (active) setLoading(false)
      }
    }

    void refresh()

    const interval = window.setInterval(() => {
      void refresh()
    }, 15000)

    const handleFocus = () => {
      void refresh()
    }

    window.addEventListener('focus', handleFocus)

    return () => {
      active = false
      window.clearInterval(interval)
      window.removeEventListener('focus', handleFocus)
    }
  }, [load])

  const alerts = center?.alerts ?? []
  const unreadCount = center?.unreadCount ?? 0
  const totalCount = alerts.length
  const readCount = Math.max(0, totalCount - unreadCount)

  const availableTypes = useMemo(
    () => [...new Set(alerts.map((alert) => alert.type))],
    [alerts],
  )

  const filteredAlerts = useMemo(() => {
    const query = search.trim().toLowerCase()

    return alerts.filter((alert) => {
      const matchesStatus =
        statusFilter === 'ALL' ||
        (statusFilter === 'UNREAD' && !alert.isRead) ||
        (statusFilter === 'READ' && alert.isRead)

      const matchesType =
        typeFilter === 'ALL' || alert.type === typeFilter

      const matchesSearch =
        !query ||
        alert.title.toLowerCase().includes(query) ||
        alert.message.toLowerCase().includes(query) ||
        notificationLabel(alert.type).toLowerCase().includes(query)

      return matchesStatus && matchesType && matchesSearch
    })
  }, [alerts, search, statusFilter, typeFilter])

  const downloadPdf = async (endpoint: string, filename: string) => {
    const { data } = await api.get<Blob>(endpoint, {
      responseType: 'blob',
    })

    const url = URL.createObjectURL(data)
    const link = document.createElement('a')
    link.href = url
    link.download = filename
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(url)
  }

  const downloadInvoice = async (invoiceId: number) => {
    setError('')
    setMessage('')
    setDownloadingInvoiceId(invoiceId)

    try {
      await downloadPdf(
        user?.role === 'CLIENT'
          ? `/portal/invoices/${invoiceId}/pdf`
          : `/invoices/${invoiceId}/pdf`,
        `invoice-${invoiceId}.pdf`,
      )
      setMessage('Invoice PDF downloaded successfully.')
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    } finally {
      setDownloadingInvoiceId(null)
    }
  }

  const downloadReceipt = async (paymentId: number) => {
    setError('')
    setMessage('')
    setDownloadingReceiptId(paymentId)

    try {
      await downloadPdf(
        user?.role === 'CLIENT'
          ? `/portal/payments/${paymentId}/receipt`
          : `/payments/${paymentId}/receipt`,
        `payment-receipt-${paymentId}.pdf`,
      )
      setMessage('Payment receipt downloaded successfully.')
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    } finally {
      setDownloadingReceiptId(null)
    }
  }

  const markRead = async (alertId: number) => {
    setError('')
    setMessage('')
    setMarkingId(alertId)

    try {
      await api.put(`/notifications/${alertId}/read`)
      await load()
      setMessage('Notification marked as read successfully.')
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    } finally {
      setMarkingId(null)
    }
  }

  const markAllRead = async () => {
    setError('')
    setMessage('')
    setMarkingAll(true)

    try {
      await api.post('/portal/notifications/read-all')
      await load()
      setMessage('All notifications marked as read successfully.')
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    } finally {
      setMarkingAll(false)
    }
  }

  const saveRules = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setMessage('')

    if (
      !Number.isInteger(rule.daysBeforeDue) ||
      rule.daysBeforeDue < 0 ||
      rule.daysBeforeDue > 90
    ) {
      setError('Days before due must be between 0 and 90.')
      return
    }

    if (
      !Number.isInteger(rule.firstOverdueAfterDays) ||
      rule.firstOverdueAfterDays < 1 ||
      rule.firstOverdueAfterDays > 365
    ) {
      setError('First overdue reminder must be between 1 and 365 days.')
      return
    }

    if (
      !Number.isInteger(rule.repeatEveryDays) ||
      rule.repeatEveryDays < 1 ||
      rule.repeatEveryDays > 90
    ) {
      setError('Repeat interval must be between 1 and 90 days.')
      return
    }

    if (!Number.isFinite(rule.minimumBalance) || rule.minimumBalance < 0) {
      setError('Minimum balance cannot be negative.')
      return
    }

    setSaving(true)

    try {
      const { data } = await api.post<ReminderRule>(
        '/notifications/reminders/rules',
        rule,
      )

      setRule(data)
      setMessage('Payment reminder rules saved successfully.')
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    } finally {
      setSaving(false)
    }
  }

  const changeNumber = (
    key: keyof Omit<ReminderRule, 'enabled'>,
    value: string,
  ) => {
    setRule((current) => ({
      ...current,
      [key]: value === '' ? 0 : Number(value),
    }))
  }

  return (
    <div className="notifications-page space-y-6 pb-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <SectionHeading
          title="Notifications"
          subtitle={
            canEditRules
              ? 'Stay informed about important alerts and manage payment reminders.'
              : 'Stay updated with your invoice and payment notifications.'
          }
        />

        <div className="flex items-center gap-2 rounded-full border border-[#DCE5F0] bg-white px-4 py-2 shadow-sm">
          <span className={`h-2.5 w-2.5 rounded-full ${unreadCount > 0 ? 'bg-amber-500' : 'bg-teal-500'}`} />
          <span className="text-sm font-semibold text-[#475569]">
            {unreadCount > 0 ? `${unreadCount} unread` : 'All caught up'}
          </span>
        </div>
      </div>

      {error && <Feedback type="error" message={error} />}
      {message && <Feedback type="success" message={message} />}

      {user?.role === 'CLIENT' && unreadCount > 0 && (
        <div className="flex justify-end">
          <Button
            variant="secondary"
            isLoading={markingAll}
            disabled={markingAll || markingId !== null}
            onClick={() => void markAllRead()}
          >
            Mark all read
          </Button>
        </div>
      )}

      <section className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
        <SummaryCard
          title="Total notifications"
          value={totalCount}
          description="All available alerts"
          icon="total"
          tone="blue"
        />
        <SummaryCard
          title="Unread notifications"
          value={unreadCount}
          description="Waiting for your attention"
          icon="unread"
          tone="amber"
        />
        <SummaryCard
          title="Read notifications"
          value={readCount}
          description="Notifications already reviewed"
          icon="read"
          tone="teal"
        />
      </section>

      <section className={`grid items-start gap-5 ${canEditRules ? 'xl:grid-cols-[minmax(0,1.55fr)_minmax(340px,0.85fr)]' : 'grid-cols-1'}`}>
        <div className="min-w-0 overflow-hidden rounded-2xl border border-[#E2E8F0] bg-white shadow-sm">
          <div className="border-b border-[#E8EEF5] p-5 sm:p-6">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <div className="flex items-center gap-2">
                  <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-blue-50 text-blue-600">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-5 w-5">
                      <path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9ZM10 21h4" strokeLinecap="round" strokeLinejoin="round" />
                    </svg>
                  </div>
                  <h2 className="text-lg font-bold text-[#172B4D]">Alert center</h2>
                </div>
                <p className="mt-2 text-sm text-[#64748B]">
                  Review and manage your latest notifications.
                </p>
              </div>

              <Badge
                status={unreadCount > 0 ? 'warning' : 'success'}
                label={`${unreadCount} unread`}
              />
            </div>

            <div className="mt-5 grid gap-3 lg:grid-cols-[minmax(0,1fr)_220px]">
              <Input
                label="Search notifications"
                placeholder="Search by title or message..."
                value={search}
                onChange={(event) => setSearch(event.target.value)}
              />

              <div>
                <label className="mb-2 block text-sm font-medium text-[#475569]">
                  Notification type
                </label>
                <select
                  value={typeFilter}
                  onChange={(event) => setTypeFilter(event.target.value)}
                  className="h-11 w-full rounded-xl border border-[#D5DEEA] bg-white px-3 text-sm font-medium text-[#172B4D] outline-none transition focus:border-blue-500 focus:ring-4 focus:ring-blue-500/10"
                >
                  <option value="ALL">All types</option>
                  {availableTypes.map((type) => (
                    <option key={type} value={type}>
                      {notificationLabel(type)}
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div className="mt-4 flex flex-wrap items-center gap-2">
              <span className="mr-1 text-xs font-semibold uppercase tracking-wider text-[#94A3B8]">
                Filter:
              </span>
              {([
                { value: 'ALL', label: 'All notifications', count: totalCount },
                { value: 'UNREAD', label: 'Unread', count: unreadCount },
                { value: 'READ', label: 'Read', count: readCount },
              ] as const).map((filter) => (
                <button
                  key={filter.value}
                  type="button"
                  onClick={() => setStatusFilter(filter.value)}
                  className={`inline-flex items-center gap-2 rounded-full px-4 py-2 text-xs font-semibold transition ${
                    statusFilter === filter.value
                      ? 'bg-[#172B4D] text-white shadow-sm'
                      : 'border border-[#E2E8F0] bg-white text-[#64748B] hover:border-[#CBD5E1] hover:bg-[#F8FAFC]'
                  }`}
                >
                  {filter.label}
                  <span className={`rounded-full px-1.5 py-0.5 text-[10px] ${
                    statusFilter === filter.value
                      ? 'bg-white/15 text-white'
                      : 'bg-[#F1F5F9] text-[#64748B]'
                  }`}>
                    {filter.count}
                  </span>
                </button>
              ))}
            </div>
          </div>

          <div className="space-y-3 p-4 sm:p-5">
            {loading ? (
              <div className="rounded-xl border border-dashed border-[#CBD5E1] bg-[#F8FAFC] px-5 py-12 text-center">
                <div className="mx-auto h-7 w-7 animate-spin rounded-full border-2 border-[#CBD5E1] border-t-blue-600" />
                <p className="mt-3 text-sm font-medium text-[#64748B]">
                  Loading notifications...
                </p>
              </div>
            ) : filteredAlerts.length ? (
              filteredAlerts.map((alert) => (
                <article
                  key={alert.id}
                  className={`group relative overflow-hidden rounded-xl border p-4 transition duration-200 hover:shadow-md sm:p-5 ${
                    alert.isRead
                      ? 'border-[#E8EEF5] bg-white'
                      : 'border-blue-200 bg-blue-50/30'
                  }`}
                >
                  {!alert.isRead && (
                    <div className="absolute bottom-0 left-0 top-0 w-1 bg-blue-500" />
                  )}

                  <div className="flex items-start gap-3">
                    <div className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-xl ${
                      alert.isRead
                        ? 'bg-[#F1F5F9] text-[#64748B]'
                        : 'bg-blue-100 text-blue-700'
                    }`}>
                      <NotificationIcon type={alert.type} />
                    </div>

                    <div className="min-w-0 flex-1">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <Badge
                          status={notificationStyle(alert.type)}
                          label={notificationLabel(alert.type)}
                        />
                        <span className="text-xs text-[#94A3B8]">
                          {new Date(alert.createdAt).toLocaleString()}
                        </span>
                      </div>

                      <h3 className="mt-3 text-sm font-bold text-[#172B4D] sm:text-base">
                        {alert.title}
                      </h3>

                      <p className="mt-2 text-sm leading-6 text-[#64748B]">
                        {alert.message}
                      </p>

                      <div className="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-[#E8EEF5] pt-3">
                        <span className={`inline-flex items-center gap-1.5 text-xs font-semibold ${
                          alert.isRead ? 'text-[#94A3B8]' : 'text-blue-700'
                        }`}>
                          <span className={`h-1.5 w-1.5 rounded-full ${
                            alert.isRead ? 'bg-[#CBD5E1]' : 'bg-blue-500'
                          }`} />
                          {alert.isRead ? 'Read' : 'Unread'}
                        </span>

                        <div className="flex flex-wrap items-center gap-2">
                          {alert.invoiceId != null && (
                            <Button
                              variant="secondary"
                              className="h-9 rounded-lg px-3 text-xs"
                              isLoading={downloadingInvoiceId === alert.invoiceId}
                              disabled={downloadingInvoiceId !== null || downloadingReceiptId !== null}
                              onClick={() => void downloadInvoice(alert.invoiceId!)}
                            >
                              View Invoice
                            </Button>
                          )}

                          {alert.paymentId != null && (
                            <Button
                              variant="secondary"
                              className="h-9 rounded-lg px-3 text-xs"
                              isLoading={downloadingReceiptId === alert.paymentId}
                              disabled={downloadingInvoiceId !== null || downloadingReceiptId !== null}
                              onClick={() => void downloadReceipt(alert.paymentId!)}
                            >
                              View Receipt
                            </Button>
                          )}

                          {!alert.isRead && (
                            <Button
                              variant="secondary"
                              className="h-9 rounded-lg px-3 text-xs"
                              isLoading={markingId === alert.id}
                              disabled={markingId !== null || markingAll}
                              onClick={() => void markRead(alert.id)}
                            >
                              Mark as read
                            </Button>
                          )}
                        </div>
                      </div>
                    </div>
                  </div>
                </article>
              ))
            ) : (
              <div className="rounded-xl border border-dashed border-[#CBD5E1] bg-[#F8FAFC] px-5 py-10">
                <EmptyState
                  title={alerts.length ? 'No matching notifications' : "You're all caught up"}
                  description={
                    alerts.length
                      ? 'Try changing your search or notification filters.'
                      : 'New security, payment and financial alerts will appear here.'
                  }
                />
              </div>
            )}
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 border-t border-[#E8EEF5] bg-[#F8FAFC] px-5 py-3">
            <p className="text-xs text-[#64748B]">
              Showing <span className="font-semibold text-[#172B4D]">{filteredAlerts.length}</span> of {totalCount} notifications
            </p>
            {(search || statusFilter !== 'ALL' || typeFilter !== 'ALL') && (
              <button
                type="button"
                onClick={() => {
                  setSearch('')
                  setStatusFilter('ALL')
                  setTypeFilter('ALL')
                }}
                className="text-xs font-semibold text-blue-600 transition hover:text-blue-800"
              >
                Clear filters
              </button>
            )}
          </div>
        </div>

        {canEditRules && (
          <div className="min-w-0 overflow-hidden rounded-2xl border border-[#E2E8F0] bg-white shadow-sm">
            <form onSubmit={(event) => void saveRules(event)}>
              <div className="border-b border-[#E8EEF5] p-5">
                <div className="flex items-center gap-3">
                  <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-indigo-50 text-indigo-600">
                    <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-5 w-5">
                      <circle cx="12" cy="12" r="9" />
                      <path d="M12 7v5l3 2" strokeLinecap="round" />
                    </svg>
                  </div>
                  <div>
                    <h2 className="text-lg font-bold text-[#172B4D]">
                      Payment reminder rules
                    </h2>
                    <p className="mt-1 text-xs text-[#64748B]">
                      Automated client payment reminders
                    </p>
                  </div>
                </div>
              </div>

              <div className="space-y-5 p-5">
                <div className="rounded-xl border border-indigo-100 bg-indigo-50/60 p-4">
                  <p className="text-sm font-bold text-[#172B4D]">
                    Reminder settings
                  </p>
                  <p className="mt-1.5 text-xs leading-5 text-[#64748B]">
                    Configure when clients receive reminders for eligible outstanding invoices.
                  </p>
                </div>

                <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-1 2xl:grid-cols-2">
                  <Input
                    label="Days before due"
                    type="number"
                    min="0"
                    max="90"
                    value={rule.daysBeforeDue}
                    onChange={(event) => changeNumber('daysBeforeDue', event.target.value)}
                  />

                  <Input
                    label="First overdue reminder (days)"
                    type="number"
                    min="1"
                    max="365"
                    value={rule.firstOverdueAfterDays}
                    onChange={(event) => changeNumber('firstOverdueAfterDays', event.target.value)}
                  />

                  <Input
                    label="Repeat interval (days)"
                    type="number"
                    min="1"
                    max="90"
                    value={rule.repeatEveryDays}
                    onChange={(event) => changeNumber('repeatEveryDays', event.target.value)}
                  />

                  <Input
                    label={`Minimum balance (${currency})`}
                    type="number"
                    min="0"
                    step="0.01"
                    value={rule.minimumBalance}
                    onChange={(event) => changeNumber('minimumBalance', event.target.value)}
                  />
                </div>

                <div className="rounded-xl border border-[#E2E8F0] bg-[#F8FAFC] p-4">
                  <label className="flex cursor-pointer items-start gap-3">
                    <input
                      type="checkbox"
                      checked={rule.enabled}
                      onChange={(event) =>
                        setRule((current) => ({
                          ...current,
                          enabled: event.target.checked,
                        }))
                      }
                      className="mt-0.5 h-4 w-4 accent-[#172B4D]"
                    />
                    <span>
                      <span className="block text-sm font-bold text-[#172B4D]">
                        Enable automated reminders
                      </span>
                      <span className="mt-1 block text-xs leading-5 text-[#64748B]">
                        Allow configured rules to generate eligible client portal notifications.
                      </span>
                    </span>
                  </label>
                </div>

                <div className="rounded-xl border border-[#E2E8F0] bg-white p-4">
                  <p className="text-xs font-semibold uppercase tracking-wide text-[#64748B]">
                    Minimum outstanding balance
                  </p>
                  <p className="mt-2 text-2xl font-bold text-[#172B4D]">
                    {money(rule.minimumBalance, currency)}
                  </p>
                  <p className="mt-1 text-xs leading-5 text-[#94A3B8]">
                    Only invoices meeting this balance rule are considered.
                  </p>
                </div>

                <Button
                  type="submit"
                  className="w-full"
                  isLoading={saving}
                  loadingText="Saving reminder rules..."
                >
                  Save reminder rules
                </Button>
              </div>
            </form>
          </div>
        )}
      </section>
    </div>
  )
}
