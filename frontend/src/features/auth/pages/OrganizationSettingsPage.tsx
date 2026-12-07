import { useEffect, useState, type FormEvent } from 'react'
import { Badge, Button, DataTable, Feedback, Input, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { errorMessage } from '../utils'

interface Organization {
  id: number
  name: string
  taxId: string | null
  currency: string | null
  bankDetails: string | null
}

interface OrganizationUser {
  id: number
  fullName: string
  email: string
  role: 'ADMIN' | 'MANAGER' | 'STAFF' | 'CLIENT'
  faceEnrolled: boolean
}

export function OrganizationSettingsPage() {
  const { user, updateUser } = useAuth()
  const [organization, setOrganization] = useState({ name: '', taxId: '', currency: '', bankDetails: '' })
  const [users, setUsers] = useState<OrganizationUser[]>([])
  const [invite, setInvite] = useState({ fullName: '', email: '', role: 'STAFF', temporaryPassword: '' })
  const [roleDrafts, setRoleDrafts] = useState<Record<number, string>>({})
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [isLoading, setIsLoading] = useState(false)
  const isAdmin = user?.role === 'ADMIN'

  const loadData = async () => {
    const [organizationResponse, usersResponse] = await Promise.all([
      api.get<Organization>('/org'),
      api.get<OrganizationUser[]>('/org/users'),
    ])
    const currentOrganization = organizationResponse.data
    setOrganization({
      name: currentOrganization.name,
      taxId: currentOrganization.taxId ?? '',
      currency: currentOrganization.currency ?? '',
      bankDetails: currentOrganization.bankDetails ?? '',
    })
    setUsers(usersResponse.data)
    setRoleDrafts(Object.fromEntries(usersResponse.data.map((item) => [item.id, item.role])))
  }

  useEffect(() => {
    Promise.all([api.get<Organization>('/org'), api.get<OrganizationUser[]>('/org/users')])
      .then(([organizationResponse, usersResponse]) => {
        const currentOrganization = organizationResponse.data
        setOrganization({
          name: currentOrganization.name,
          taxId: currentOrganization.taxId ?? '',
          currency: currentOrganization.currency ?? '',
          bankDetails: currentOrganization.bankDetails ?? '',
        })
        setUsers(usersResponse.data)
        setRoleDrafts(Object.fromEntries(usersResponse.data.map((item) => [item.id, item.role])))
      })
      .catch((requestError: unknown) => setError(errorMessage(requestError)))
  }, [])

  const updateOrganization = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setMessage('')
    setIsLoading(true)
    try {
      const { data } = await api.put<{ currency: string | null }>('/org', organization)
      if (user) updateUser({ ...user, currency: data.currency })
      setMessage('Organization settings have been saved.')
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const inviteUser = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setMessage('')
    setIsLoading(true)
    try {
      await api.post('/org/users', invite)
      setInvite({ fullName: '', email: '', role: 'STAFF', temporaryPassword: '' })
      await loadData()
      setMessage('Team member added.')
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const saveRole = async (member: OrganizationUser) => {
    const role = roleDrafts[member.id]
    if (role !== 'MANAGER' && role !== 'STAFF') {
      setError('Team roles can only be MANAGER or STAFF.')
      return
    }
    setError('')
    setMessage('')
    try {
      await api.put(`/org/users/${member.id}/role`, { role })
      await loadData()
      setMessage(`${member.fullName}'s role has been updated.`)
    } catch (requestError) {
      setError(errorMessage(requestError))
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeading title="Organization settings" subtitle="Manage billing details and team access." />
      {error && <Feedback type="error" message={error} />}
      {message && <Feedback type="success" message={message} />}
      <form className="grid gap-4 rounded-card border border-border bg-surface p-6 md:grid-cols-2" onSubmit={updateOrganization}>
        <h2 className="md:col-span-2 text-base font-semibold text-text">Organization details</h2>
        <Input label="Organization name" required disabled={!isAdmin} value={organization.name} onChange={(event) => setOrganization({ ...organization, name: event.target.value })} />
        <Input label="Tax ID" disabled={!isAdmin} value={organization.taxId} onChange={(event) => setOrganization({ ...organization, taxId: event.target.value })} />
        <Input label="Currency code" maxLength={3} disabled={!isAdmin} value={organization.currency} onChange={(event) => setOrganization({ ...organization, currency: event.target.value.toUpperCase() })} />
        <Input label="Bank details" disabled={!isAdmin} value={organization.bankDetails} onChange={(event) => setOrganization({ ...organization, bankDetails: event.target.value })} />
        {isAdmin && <div className="md:col-span-2"><Button type="submit" isLoading={isLoading}>Save organization</Button></div>}
      </form>
      {isAdmin && (
        <form className="grid gap-4 rounded-card border border-border bg-surface p-6 md:grid-cols-2" onSubmit={inviteUser}>
          <h2 className="md:col-span-2 text-base font-semibold text-text">Invite a team member</h2>
          <Input label="Full name" required value={invite.fullName} onChange={(event) => setInvite({ ...invite, fullName: event.target.value })} />
          <Input label="Email address" type="email" required value={invite.email} onChange={(event) => setInvite({ ...invite, email: event.target.value })} />
          <Input label="Role (MANAGER or STAFF)" required value={invite.role} onChange={(event) => setInvite({ ...invite, role: event.target.value.toUpperCase() })} />
          <Input label="Temporary password" type="password" required minLength={12} value={invite.temporaryPassword} onChange={(event) => setInvite({ ...invite, temporaryPassword: event.target.value })} />
          <div className="md:col-span-2"><Button type="submit" variant="invite" isLoading={isLoading}>Invite team member</Button></div>
        </form>
      )}
      <section className="space-y-3">
        <SectionHeading title="Team members" subtitle={`${users.length} organization users`} />
        <DataTable headers={['Name', 'Email', 'Role', 'Face verification', ...(isAdmin ? ['Update role'] : [])]}>
          {users.map((member) => (
            <tr key={member.id}>
              <td className="px-4 py-3 font-medium">{member.fullName}</td>
              <td className="px-4 py-3">{member.email}</td>
              <td className="px-4 py-3"><Badge status={member.role === 'ADMIN' ? 'neutral' : 'success'} label={member.role} /></td>
              <td className="px-4 py-3">{member.faceEnrolled ? 'Enrolled' : 'Not enrolled'}</td>
              {isAdmin && (
                <td className="px-4 py-3">
                  {member.role === 'ADMIN' ? <span className="text-muted">Protected</span> : (
                    <div className="flex items-end gap-2">
                      <Input label={`Role for ${member.fullName}`} value={roleDrafts[member.id] ?? member.role} onChange={(event) => setRoleDrafts({ ...roleDrafts, [member.id]: event.target.value.toUpperCase() })} />
                      <Button variant="secondary" onClick={() => void saveRole(member)}>Save</Button>
                    </div>
                  )}
                </td>
              )}
            </tr>
          ))}
        </DataTable>
      </section>
    </div>
  )
}
