/**
 * Clients Page component/module.
 * Props are declared by the component types in this module.
 * API integration: communicates with backend services through the shared Axios client or API routes.
 */
import { useEffect, useMemo, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { Badge, Button, DataTable, Dialog, EmptyState, Feedback, Input, MetricCard, SectionHeading } from '../../../components/ui'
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
  portalLinked?: boolean
  portalInvitationPending?: boolean
  createdAt: string
}

interface ClientForm {
  name: string
  email: string
  phone: string
  address: string
  taxNo: string
}

const emptyForm: ClientForm = {
  name: '',
  email: '',
  phone: '',
  address: '',
  taxNo: '',
}

export function ClientsPage() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const currency = user?.currency ?? 'USD'
  const [clients, setClients] = useState<Client[]>([])
  const [search, setSearch] = useState('')
  const [form, setForm] = useState<ClientForm>(emptyForm)
  const [editingId, setEditingId] = useState<number | null>(null)
  const [pendingDelete, setPendingDelete] = useState<Client | null>(null)
  const [dialogOpen, setDialogOpen] = useState(false)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [isLoading, setIsLoading] = useState(false)

  const loadClients = async () => {
    const { data } = await api.get<Client[]>('/clients', { params: { search } })
    setClients(data)
  }

  useEffect(() => {
    const refresh = () => {
      void api.get<Client[]>('/clients', { params: { search } })
        .then(({ data }) => setClients(data))
        .catch((requestError: unknown) => setError(billingErrorMessage(requestError)))
    }
    refresh()
    const interval = window.setInterval(refresh, 15000)
    window.addEventListener('focus', refresh)
    return () => {
      window.clearInterval(interval)
      window.removeEventListener('focus', refresh)
    }
  }, [search])

  const totals = useMemo(() => clients.reduce(
    (result, client) => ({
      billed: result.billed + Number(client.totalBilled),
      outstanding: result.outstanding + Number(client.outstandingBalance),
    }),
    { billed: 0, outstanding: 0 },
  ), [clients])

  const openNew = () => {
    setEditingId(null)
    setForm(emptyForm)
    setError('')
    setDialogOpen(true)
  }

  const openEdit = (client: Client) => {
    setEditingId(client.id)
    setForm({
      name: client.name,
      email: client.email ?? '',
      phone: client.phone ?? '',
      address: client.address ?? '',
      taxNo: client.taxNo ?? '',
    })
    setError('')
    setDialogOpen(true)
  }

  const saveClient = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setIsLoading(true)
    setError('')
    setMessage('')
    try {
      if (editingId === null) await api.post('/clients', form)
      else await api.put(`/clients/${editingId}`, form)
      setDialogOpen(false)
      await loadClients()
      setMessage(editingId === null ? 'Client added.' : 'Client updated.')
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const deleteClient = async () => {
    if (!pendingDelete) return
    setError('')
    try {
      await api.delete(`/clients/${pendingDelete.id}`)
      await loadClients()
      setMessage(`${pendingDelete.name} was permanently deleted.`)
      setPendingDelete(null)
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    }
  }

  const navigateToClient = (id: number) => {
    navigate(`/clients/${id}`)
  }

  const inviteToPortal = async (client: Client) => {
    if (!client.email) {
      setError('An email address is required to invite this client.')
      return
    }
    setError('')
    setMessage('')
    try {
      await api.post('/org/invitations', {
        email: client.email,
        fullName: client.name,
        clientId: client.id,
        role: 'CLIENT',
      })
      setMessage(`Portal invitation sent to ${client.email}.`)
      await loadClients()
    } catch (requestError) {
      setError(billingErrorMessage(requestError))
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeading
        title="Clients"
        subtitle="Manage client records, balances, and portal access."
        action={<Button onClick={openNew}>Add client</Button>}
      />
      {error && <Feedback type="error" message={error} />}
      {message && <Feedback type="success" message={message} />}
      <div className="grid gap-4 sm:grid-cols-3">
        <MetricCard label="Clients" value={clients.length} context="In this organization" />
        <MetricCard label="Total billed" value={money(totals.billed, currency)} context="Across listed clients" />
        <MetricCard label="Outstanding" value={money(totals.outstanding, currency)} context="Open invoice balances" />
      </div>
      <Input label="Search clients" type="search" value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Search name or email" />
      {clients.length === 0 ? (
        <EmptyState
          title={search ? 'No matching clients' : 'No clients yet'}
          description={search ? 'Try another name or email.' : 'Add your first client to start preparing quotations and invoices.'}
          action={!search && <Button onClick={openNew}>Add client</Button>}
        />
      ) : (
        <DataTable headers={['Client', 'Email', 'Total billed', 'Outstanding', 'Late payments', 'Portal', 'Actions']}>
          {clients.map((client) => (
            <tr key={client.id}>
              <td className="px-4 py-3 font-medium">
                <Button variant="secondary" className="!h-auto !border-0 !px-0 !py-0 text-link hover:underline" onClick={() => navigateToClient(client.id)}>{client.name}</Button>
              </td>
              <td className="px-4 py-3">{client.email ?? '—'}</td>
              <td className="px-4 py-3">{money(client.totalBilled, currency)}</td>
              <td className="px-4 py-3">{money(client.outstandingBalance, currency)}</td>
              <td className="px-4 py-3"><Badge status={client.latePaymentCount > 0 ? 'warning' : 'success'} label={String(client.latePaymentCount)} /></td>
              <td className="px-4 py-3">
                {(client.portalLinked ?? client.portalAccountEnabled) ? (
                  <Badge status="success" label="Portal Linked" />
                ) : client.portalInvitationPending ? (
                  <Badge status="warning" label="Invited" />
                ) : (
                  <Button variant="invite" className="h-9 px-3" onClick={() => void inviteToPortal(client)}>Invite to Portal</Button>
                )}
              </td>
              <td className="px-4 py-3">
                <div className="flex gap-2">
                  <Button variant="secondary" className="h-9 px-3" onClick={() => openEdit(client)}>Edit</Button>
                  <Button variant="destructive" className="h-9 px-3" onClick={() => setPendingDelete(client)}>Delete</Button>
                </div>
              </td>
            </tr>
          ))}
        </DataTable>
      )}
      <Dialog
        open={dialogOpen}
        onOpenChange={setDialogOpen}
        title={editingId === null ? 'Add client' : 'Edit client'}
        description="Client records are private to your organization."
      >
        <form className="space-y-4" onSubmit={saveClient}>
          <Input label="Client name" required value={form.name} onChange={(event) => setForm({ ...form, name: event.target.value })} />
          <Input label="Email" type="email" value={form.email} onChange={(event) => setForm({ ...form, email: event.target.value })} />
          <Input label="Phone" type="tel" value={form.phone} onChange={(event) => setForm({ ...form, phone: event.target.value })} />
          <Input label="Address" value={form.address} onChange={(event) => setForm({ ...form, address: event.target.value })} />
          <Input label="Tax number" value={form.taxNo} onChange={(event) => setForm({ ...form, taxNo: event.target.value })} />
          {error && <Feedback type="error" message={error} />}
          <Button type="submit" className="w-full" isLoading={isLoading}>{editingId === null ? 'Create client' : 'Save client'}</Button>
        </form>
      </Dialog>
      <Dialog
        open={pendingDelete !== null}
        onOpenChange={(open) => { if (!open) setPendingDelete(null) }}
        title="Permanently delete client"
        description={pendingDelete ? `Permanently delete ${pendingDelete.name} and associated billing records? This cannot be undone.` : ''}
      >
        {error && <Feedback type="error" message={error} />}
        <div className="flex justify-end gap-3">
          <Button variant="secondary" onClick={() => setPendingDelete(null)}>Cancel</Button>
          <Button variant="destructive" onClick={() => void deleteClient()}>Delete permanently</Button>
        </div>
      </Dialog>
    </div>
  )
}
