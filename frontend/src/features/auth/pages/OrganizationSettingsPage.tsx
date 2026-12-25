/**
 * Organization settings component/module.
 * Purpose: Displays and updates organization configuration and organization-level administration.
 * Props/state: No dedicated props contract; state is local to this screen.
 * Backend API: /organizations.
 */
import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { Badge, Button, DataTable, Feedback, Input, SectionHeading } from '../../../components/ui'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { errorMessage } from '../utils'
import type { Branch } from '../components/BranchSelector'

interface Organization {
  id: number
  name: string
  taxId: string | null
  currency: string | null
  bankDetails: string | null
  email: string | null
  phone: string | null
  address: string | null
  timezone: string | null
}

interface OrganizationUser {
  id: number
  fullName: string
  email: string
  role: 'ADMIN' | 'MANAGER' | 'CLIENT'
  faceEnrolled: boolean
}

export function OrganizationSettingsPage() {
  const { user, updateUser } = useAuth()
  const [organization, setOrganization] = useState({
    name: '', taxId: '', currency: '', bankDetails: '', email: '', phone: '', address: '', timezone: '',
  })
  const [users, setUsers] = useState<OrganizationUser[]>([])
  const [invite, setInvite] = useState({ fullName: '', email: '' })
  const [inviteLink, setInviteLink] = useState('')
  const [branches, setBranches] = useState<Branch[]>([])
  const [branchName, setBranchName] = useState('')
  const [branchCode, setBranchCode] = useState('')
  const [memberId, setMemberId] = useState<number | null>(null)
  const [assignment, setAssignment] = useState<number[]>([])
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [isLoading, setIsLoading] = useState(false)
  const isAdmin = user?.role === 'ADMIN'

  const loadData = useCallback(async () => {
    const [organizationResponse, usersResponse, branchResponse] = await Promise.all([
      api.get<Organization>('/org'),
      isAdmin ? api.get<OrganizationUser[]>('/org/users') : Promise.resolve({ data: [] }),
      api.get<Branch[]>('/org/branches'),
    ])
    const currentOrganization = organizationResponse.data
    setOrganization({
      name: currentOrganization.name,
      taxId: currentOrganization.taxId ?? '',
      currency: currentOrganization.currency ?? '',
      bankDetails: currentOrganization.bankDetails ?? '',
      email: currentOrganization.email ?? '',
      phone: currentOrganization.phone ?? '',
      address: currentOrganization.address ?? '',
      timezone: currentOrganization.timezone ?? '',
    })
    setUsers(usersResponse.data)
    setBranches(branchResponse.data)
  }, [isAdmin])

  useEffect(() => {
    const timer = window.setTimeout(() => {
      void loadData().catch((requestError: unknown) => setError(errorMessage(requestError)))
    }, 0)
    return () => window.clearTimeout(timer)
  }, [loadData])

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
      const { data } = await api.post<{ token: string }>('/org/invitations', invite)
      setInvite({ fullName: '', email: '' })
      setInviteLink(`${window.location.origin}${window.location.pathname}#/accept-invitation?token=${data.token}`)
      setMessage('Invitation link created. Share it with the team member. It expires in 48 hours.')
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const changeBranch = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    try {
      await api.post('/org/branches', { name: branchName, code: branchCode || null })
      setBranchName('')
      setBranchCode('')
      await loadData()
      window.dispatchEvent(new Event('olgax-branches-changed'))
    } catch (requestError) {
      setError(errorMessage(requestError))
    }
  }

  const openAssignments = async (id: number) => {
    try {
      const { data } = await api.get<number[]>(`/org/users/${id}/branches`)
      setMemberId(id)
      setAssignment(data)
    } catch (requestError) {
      setError(errorMessage(requestError))
    }
  }

  const saveAssignments = async () => {
    try {
      await api.put(`/org/users/${memberId}/branches`, { branchIds: assignment })
      setMemberId(null)
      setMessage('Branch assignments saved.')
    } catch (requestError) {
      setError(errorMessage(requestError))
    }
  }

  const updateBranchStatus = async (branch: Branch, active: boolean) => {
    try {
      await api.patch(`/org/branches/${branch.id}/status`, { active })
      await loadData()
      window.dispatchEvent(new Event('olgax-branches-changed'))
    } catch (requestError) {
      setError(errorMessage(requestError))
    }
  }

  const deleteBranch = async (branch: Branch) => {
    try {
      await api.delete(`/org/branches/${branch.id}`)
      await loadData()
      window.dispatchEvent(new Event('olgax-branches-changed'))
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
        <Input label="Billing address" maxLength={1000} disabled={!isAdmin} value={organization.address} onChange={(event) => setOrganization({ ...organization, address: event.target.value })} />
        <Input label="Billing email" type="email" disabled={!isAdmin} value={organization.email} onChange={(event) => setOrganization({ ...organization, email: event.target.value })} />
        <Input label="Phone" maxLength={50} disabled={!isAdmin} value={organization.phone} onChange={(event) => setOrganization({ ...organization, phone: event.target.value })} />
        <Input label="Business timezone" placeholder="Asia/Colombo" maxLength={80} disabled={!isAdmin} value={organization.timezone} onChange={(event) => setOrganization({ ...organization, timezone: event.target.value })} />
        {isAdmin && <div className="md:col-span-2"><Button type="submit" isLoading={isLoading}>Save organization</Button></div>}
      </form>
      {isAdmin && (
        <form className="grid gap-4 rounded-card border border-border bg-surface p-6 md:grid-cols-2" onSubmit={inviteUser}>
          <h2 className="md:col-span-2 text-base font-semibold text-text">Invite a team member</h2>
          <Input label="Full name" required value={invite.fullName} onChange={(event) => setInvite({ ...invite, fullName: event.target.value })} />
          <Input label="Email address" type="email" required value={invite.email} onChange={(event) => setInvite({ ...invite, email: event.target.value })} />
          <div className="md:col-span-2"><Button type="submit" variant="invite" isLoading={isLoading}>Invite team member</Button></div>
          {inviteLink && <div className="md:col-span-2"><Input label="Invitation link" readOnly value={inviteLink} /></div>}
        </form>
      )}
      {isAdmin && <section className="space-y-4 rounded-card border border-border bg-surface p-6">
        <div>
          <h2 className="text-base font-semibold text-[#0F172A]">Branches</h2>
          <p className="mt-1 text-sm text-muted">Manage locations and operating scope for this organization.</p>
        </div>
        <form className="flex flex-col items-end gap-3 sm:flex-row" onSubmit={changeBranch}>
          <div className="w-full sm:flex-1">
            <Input label="Branch name" required maxLength={200} value={branchName} onChange={(event) => setBranchName(event.target.value)} />
          </div>
          <div className="w-full sm:w-56">
            <Input label="Branch code (optional)" placeholder="CMB-01" maxLength={50} value={branchCode} onChange={(event) => setBranchCode(event.target.value)} />
          </div>
          <Button type="submit" className="w-full whitespace-nowrap bg-[#062356] hover:bg-[#062356]/90 sm:w-auto">Add branch</Button>
        </form>
        <div className="mt-4 divide-y divide-[#E2E8F0] overflow-hidden rounded-lg border border-[#E2E8F0]">
          {branches.map((branch) => {
            const isActive = branch.isActive !== false
            const isDefault = branch.isDefault || branch.defaultBranch
            return (
              <div key={branch.id} className="grid gap-3 bg-white px-4 py-4 transition-colors hover:bg-[#F8FAFC] md:grid-cols-[minmax(0,1fr)_120px_auto] md:items-center">
                <div className="flex min-w-0 items-center gap-3">
                  <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-[#EEF4FF] text-[#062356]">
                    <svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" className="h-5 w-5">
                      <path d="M3 21h18M5 21V7l7-4 7 4v14M9 21v-6h6v6M8 10h2m4 0h2" />
                    </svg>
                  </div>
                  <div className="min-w-0">
                    <div className="flex flex-wrap items-center gap-2">
                      <span className="truncate font-semibold text-[#0F172A]">{branch.name}</span>
                      {isDefault && <span className="rounded-full bg-[#FEF9C3] px-2 py-0.5 text-xs font-semibold text-[#854D0E]">Default</span>}
                    </div>
                    <div className="mt-0.5 text-xs text-muted">{branch.code || 'No branch code'}</div>
                  </div>
                </div>
                <div>
                  <Badge status={isActive ? 'success' : 'neutral'} label={isActive ? 'Active' : 'Closed'} />
                </div>
                <div className="flex flex-wrap items-center gap-2 md:justify-end">
                  <Button variant="secondary" className="h-10 px-3" onClick={() => void updateBranchStatus(branch, !isActive)}>
                    {isActive ? 'Close' : 'Reopen'}
                  </Button>
                  {!isDefault && (
                    <Button variant="destructive" className="h-10 px-3" onClick={() => void deleteBranch(branch)}>Delete</Button>
                  )}
                </div>
              </div>
            )
          })}
          {branches.length === 0 && (
            <div className="bg-white px-4 py-8 text-center text-sm text-muted">No branches have been added.</div>
          )}
        </div>
        {memberId !== null && <div className="space-y-2">
          <h3 className="font-medium text-text">Branches for {users.find((item) => item.id === memberId)?.fullName}</h3>
          {branches.map((branch) => <label key={branch.id} className="flex items-center gap-2">
            <input type="checkbox" checked={assignment.includes(branch.id)} onChange={(event) => {
              setAssignment(event.target.checked ? [...assignment, branch.id] : assignment.filter((id) => id !== branch.id))
            }} /> {branch.name}
          </label>)}
          <Button onClick={() => void saveAssignments()}>Save assignments</Button>
        </div>}
      </section>}
      {isAdmin && <section className="space-y-3">
        <SectionHeading title="Team members" subtitle={`${users.length} organization users`} />
        <DataTable headers={['Name', 'Email', 'Role', 'Face verification', ...(isAdmin ? ['Branch access'] : [])]}>
          {users.map((member) => (
            <tr key={member.id}>
              <td className="px-4 py-3 font-medium">{member.fullName}</td>
              <td className="px-4 py-3">{member.email}</td>
              <td className="px-4 py-3"><Badge status={member.role === 'ADMIN' ? 'neutral' : 'success'} label={member.role} /></td>
              <td className="px-4 py-3">{member.faceEnrolled ? 'Enrolled' : 'Not enrolled'}</td>
              {isAdmin && (
                <td className="px-4 py-3">
                  {member.role === 'MANAGER' && <Button variant="secondary" onClick={() => void openAssignments(member.id)}>Assign branches</Button>}
                </td>
              )}
            </tr>
          ))}
        </DataTable>
      </section>}
    </div>
  )
}
