/**
 * Security audit component/module.
 * Purpose: Displays authentication and account-security events for review and troubleshooting.
 * Props/state: No dedicated props contract; state is local to this screen.
 * Backend API: /audit/security endpoints.
 */
import { useEffect, useState } from 'react'
import { Badge, DataTable, Feedback, MetricCard, SectionHeading } from '../../../components/ui'
import api from '../../../lib/axios'
import { errorMessage } from '../utils'

interface AuditLog {
  id: number
  action: string
  userName: string
  userEmail: string | null
  ipAddress: string | null
  location: string | null
  verificationResult: string | null
  createdAt: string
}

interface AuditSummary {
  totalLogins: number
  highRiskBlocked: number
  enrolledUsers: number
  logs: AuditLog[]
}

export function SecurityAuditPage() {
  const [summary, setSummary] = useState<AuditSummary | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    api.get<AuditSummary>('/org/audit-logs')
      .then(({ data }) => setSummary(data))
      .catch((requestError: unknown) => setError(errorMessage(requestError)))
  }, [])

  return (
    <div className="space-y-6">
      <SectionHeading title="Security audit" subtitle="Recent organization sign-ins and security events." />
      {error && <Feedback type="error" message={error} />}
      {summary && (
        <>
          <div className="grid gap-4 sm:grid-cols-3">
            <MetricCard label="Total logins" value={summary.totalLogins} context="Successful logins in the last 30 days" />
            <MetricCard label="High-risk blocked" value={summary.highRiskBlocked} context="Failed face-verification challenges" />
            <MetricCard label="Enrolled users" value={summary.enrolledUsers} context="Users with a face template" />
          </div>
          <DataTable headers={['Event', 'User', 'Risk', 'IP address', 'Location', 'Date']}>
            {summary.logs.map((log) => {
              const isHighRisk = log.action === 'LOGIN_HIGH_RISK' || log.action === 'FACE_FAILED'
              const riskLabel = isHighRisk ? 'HIGH' : 'LOW'
              return (
                <tr key={log.id}>
                  <td className="px-4 py-3 font-medium">{log.action.replaceAll('_', ' ')}</td>
                  <td className="px-4 py-3">{log.userName}<span className="block text-xs text-muted">{log.userEmail}</span></td>
                  <td className="px-4 py-3"><Badge status={isHighRisk ? (log.action === 'FACE_FAILED' ? 'error' : 'warning') : 'success'} label={riskLabel} /></td>
                  <td className="px-4 py-3">{log.ipAddress ?? '—'}</td>
                  <td className="px-4 py-3">{log.location ?? '—'}</td>
                  <td className="px-4 py-3">{new Date(log.createdAt).toLocaleString()}</td>
                </tr>
              )
            })}
            {summary.logs.length === 0 && (
              <tr><td className="px-4 py-8 text-center text-muted" colSpan={6}>No security events yet.</td></tr>
            )}
          </DataTable>
        </>
      )}
    </div>
  )
}
