/**
 * Notifications Page component/module.
 * This module has no dedicated props contract.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { Badge, Button, Callout, DataTable, EmptyState, Feedback, Input, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage } from '../../billing/utils'
import type { NotificationCenter, NotificationAlert, ReminderRule } from '../types'

const defaultRule: ReminderRule = {
  daysBeforeDue: 3,
  firstOverdueAfterDays: 1,
  repeatEveryDays: 7,
  minimumBalance: 0.01,
  enabled: false,
}

function notificationStyle(type: NotificationAlert['type']): 'success' | 'warning' | 'error' | 'neutral' {
  if (type === 'SECURITY_ALERT' || type === 'ANOMALY_ALERT') return 'warning'
  if (type === 'PAYMENT_REMINDER') return 'error'
  return 'neutral'
}

export function NotificationsPage() {
  const { user } = useAuth()
  const canEditRules = user?.role === 'ADMIN' || user?.role === 'MANAGER'
  const [center, setCenter] = useState<NotificationCenter | null>(null)
  const [rule, setRule] = useState<ReminderRule>(defaultRule)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [saving, setSaving] = useState(false)

  const load = useCallback(async () => {
    const requests: [Promise<{ data: NotificationCenter }>, Promise<{ data: ReminderRule }> | null] = [
      api.get<NotificationCenter>('/notifications'),
      canEditRules ? api.get<ReminderRule>('/notifications/reminders/rules') : null,
    ]
    const [alertsResponse, ruleResponse] = await Promise.all(requests.map((request) => request ?? Promise.resolve(null))) as [
      { data: NotificationCenter },
      { data: ReminderRule } | null,
    ]
    setCenter(alertsResponse.data)
    if (ruleResponse) setRule(ruleResponse.data)
  }, [canEditRules])

  useEffect(() => {
    const refresh = () => {
      void load().catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
    }
    refresh()
    const interval = window.setInterval(refresh, 15000)
    window.addEventListener('focus', refresh)
    return () => {
      window.clearInterval(interval)
      window.removeEventListener('focus', refresh)
    }
  }, [load])

  const markRead = async (alertId: number) => {
    setError('')
    try {
      await api.request({
        method: user?.role === 'CLIENT' ? 'POST' : 'PUT',
        url: user?.role === 'CLIENT'
          ? `/portal/notifications/${alertId}/read`
          : `/notifications/${alertId}/read`,
      })
      await load()
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    }
  }

  const markAllRead = async () => {
    setError('')
    try {
      await api.post('/portal/notifications/read-all')
      await load()
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    }
  }

  const saveRules = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setMessage('')
    setSaving(true)
    try {
      const { data } = await api.post<ReminderRule>('/notifications/reminders/rules', rule)
      setRule(data)
      setMessage('Reminder rules saved.')
    } catch (requestError: unknown) {
      setError(billingErrorMessage(requestError))
    } finally {
      setSaving(false)
    }
  }

  const changeNumber = (key: keyof Omit<ReminderRule, 'enabled'>, value: string) => {
    setRule((current) => ({ ...current, [key]: Number(value) }))
  }

  return (
    <div className="space-y-6">
      <SectionHeading title="Notifications" subtitle={`${center?.unreadCount ?? 0} unread alerts`} />
      {error && <Feedback type="error" message={error} />}
      {message && <Feedback type="success" message={message} />}
      {user?.role === 'CLIENT' && (center?.unreadCount ?? 0) > 0 && (
        <div className="flex justify-end">
          <Button variant="secondary" onClick={() => void markAllRead()}>Mark all read</Button>
        </div>
      )}
      {center?.alerts.length
        ? <DataTable headers={['Type', 'Alert', 'Message', 'Created', 'Action']}>
          {center.alerts.map((alert) => (
            <tr key={alert.id} className={alert.isRead ? 'opacity-65' : ''}>
              <td className="px-4 py-3"><Badge status={notificationStyle(alert.type)} label={alert.type.replaceAll('_', ' ')} /></td>
              <td className="px-4 py-3 font-medium">{alert.title}</td>
              <td className="px-4 py-3">{alert.message}</td>
              <td className="px-4 py-3 whitespace-nowrap">{new Date(alert.createdAt).toLocaleString()}</td>
              <td className="px-4 py-3">
                {!alert.isRead && <Button variant="secondary" className="h-9 px-3" onClick={() => void markRead(alert.id)}>Mark as read</Button>}
              </td>
            </tr>
          ))}
        </DataTable>
        : center && <EmptyState title="You're all caught up" description="New security, payment, and anomaly alerts will appear here." />}

      {canEditRules ? (
        <form onSubmit={(event) => void saveRules(event)} className="space-y-4 rounded-card border border-border bg-surface p-5">
          <div>
            <h2 className="font-semibold text-text">Payment reminder rules</h2>
            <p className="mt-1 text-sm text-muted">Rules create client-scoped portal notifications for eligible outstanding invoices.</p>
          </div>
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <Input label="Days before due" type="number" min="0" max="90" value={rule.daysBeforeDue}
              onChange={(event) => changeNumber('daysBeforeDue', event.target.value)} />
            <Input label="First overdue reminder (days)" type="number" min="1" max="365" value={rule.firstOverdueAfterDays}
              onChange={(event) => changeNumber('firstOverdueAfterDays', event.target.value)} />
            <Input label="Repeat interval (days)" type="number" min="1" max="90" value={rule.repeatEveryDays}
              onChange={(event) => changeNumber('repeatEveryDays', event.target.value)} />
            <Input label="Minimum balance" type="number" min="0" step="0.01" value={rule.minimumBalance}
              onChange={(event) => changeNumber('minimumBalance', event.target.value)} />
          </div>
          <label className="flex items-center gap-2 text-sm text-text">
            <input type="checkbox" checked={rule.enabled} onChange={(event) => setRule((current) => ({ ...current, enabled: event.target.checked }))}
              className="h-4 w-4 accent-primary" />
            Enable automated reminders
          </label>
          <Button type="submit" isLoading={saving} loadingText="Saving...">Save reminder rules</Button>
        </form>
      ) : (
        <Callout title="Reminder configuration">
          Only organization admins and managers can configure automated payment reminders.
        </Callout>
      )}
    </div>
  )
}
