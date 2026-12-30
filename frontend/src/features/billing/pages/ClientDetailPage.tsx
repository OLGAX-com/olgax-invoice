/**
 * Client Detail Page component/module.
 * Props are declared by the component types in this module.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Badge, Button, DataTable, EmptyState, Feedback, Input, MetricCard, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { billingErrorMessage, money } from '../utils'

interface Client {
  id: number
  name: string
  email: string | null
  phone: string | null
  address: string | null
  taxNo: string | null
  latePaymentCount: number
  totalBilled: number
  outstandingBalance: number
  portalAccountEnabled: boolean
  createdAt: string
}

interface Invoice {
  id: number
  invoiceNumber: string
  issueDate: string
  dueDate: string
  status: string
  grandTotal: number
  amountDue: number
}

export function ClientDetailPage({ clientId }: { clientId: number }) {
  const { user } = useAuth()
  const navigate = useNavigate()
  const currency = user?.currency ?? 'USD'
  const [client, setClient] = useState<Client | null>(null)
  const [invoices, setInvoices] = useState<Invoice[]>([])
  const [error, setError] = useState('')
  const [inviteLink, setInviteLink] = useState('')

  const inviteClient = async () => {
    if (!client?.email) return
    try {
      const { data } = await api.post<{ token: string }>('/org/invitations', {
        clientId: client.id, email: client.email, fullName: client.name,
      })
      setInviteLink(`${window.location.origin}/accept-invite?token=${encodeURIComponent(data.token)}`)
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    }
  }

  useEffect(() => {
    Promise.all([
      api.get<Client>(`/clients/${clientId}`),
      api.get<Invoice[]>('/invoices', { params: { clientId } }),
    ])
      .then(([clientResponse, invoiceResponse]) => {
        setClient(clientResponse.data)
        setInvoices(invoiceResponse.data)
      })
      .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
  }, [clientId])

  if (error) return <Feedback type="error" message={error} />
  if (!client) return <p className="text-sm text-muted">Loading client details...</p>

  return (
    <div className="space-y-6">
      <SectionHeading
        title={client.name}
        subtitle="Client profile and invoice history."
        action={<Button variant="secondary" onClick={() => navigate('/clients')}>Back to clients</Button>}
      />
      <div className="grid gap-4 sm:grid-cols-3">
        <MetricCard label="Total billed" value={money(client.totalBilled, currency)} />
        <MetricCard label="Outstanding balance" value={money(client.outstandingBalance, currency)} />
        <MetricCard label="Late payments" value={client.latePaymentCount} context={client.latePaymentCount === 1 ? 'late invoice' : 'late invoices'} />
      </div>
      <section className="grid gap-3 rounded-card border border-border bg-surface p-5 text-sm md:grid-cols-2">
        <p><span className="font-semibold">Email:</span> {client.email ?? '—'}</p>
        <p><span className="font-semibold">Phone:</span> {client.phone ?? '—'}</p>
        <p><span className="font-semibold">Tax number:</span> {client.taxNo ?? '—'}</p>
        <p><span className="font-semibold">Portal:</span> {client.portalAccountEnabled ? 'Enabled' : 'Not enabled'}</p>
        {user?.role === 'ADMIN' && client.email && !client.portalAccountEnabled && (
          <div className="md:col-span-2 space-y-2">
            <Button variant="secondary" onClick={() => void inviteClient()}>Create portal invitation</Button>
            {inviteLink && <Input label="Invitation link (expires in 48 hours)" readOnly value={inviteLink} />}
          </div>
        )}
        <p><span className="font-semibold">Payment history:</span> <Badge status={client.latePaymentCount > 0 ? 'warning' : 'success'} label={client.latePaymentCount > 0 ? 'LATE PAYMENTS' : 'ON TIME'} /></p>
        <p className="md:col-span-2"><span className="font-semibold">Address:</span> {client.address ?? '—'}</p>
      </section>
      <SectionHeading title="Invoice history" subtitle={`${invoices.length} invoices`} />
      {invoices.length === 0 ? (
        <EmptyState title="No invoices" description="Invoices created for this client will appear here." />
      ) : (
        <DataTable headers={['Invoice', 'Issued', 'Due', 'Status', 'Total', 'Amount due']}>
          {invoices.map((invoice) => (
            <tr key={invoice.id}>
              <td className="px-4 py-3 font-medium">{invoice.invoiceNumber}</td>
              <td className="px-4 py-3">{invoice.issueDate}</td>
              <td className="px-4 py-3">{invoice.dueDate}</td>
              <td className="px-4 py-3"><Badge status={invoice.status === 'PAID' ? 'success' : invoice.status === 'OVERDUE' ? 'error' : 'neutral'} label={invoice.status} /></td>
              <td className="px-4 py-3">{money(invoice.grandTotal, currency)}</td>
              <td className="px-4 py-3">{money(invoice.amountDue, currency)}</td>
            </tr>
          ))}
        </DataTable>
      )}
    </div>
  )
}
