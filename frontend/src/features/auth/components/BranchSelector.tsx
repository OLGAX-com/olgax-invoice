/**
 * Branch selector component/module.
 * Purpose: Presents available branches and persists the selected branch scope for the current session.
 * Props/state: Component props are declared alongside the component; authentication and branch state are integrated through hooks/context.
 * Backend API: branch and current-context endpoints.
 */
import { useEffect, useState } from 'react'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'

export interface Branch {
  id: number
  name: string
  active: boolean
  isActive: boolean
  defaultBranch: boolean
  code?: string | null
}

export function BranchSelector() {
  const { user } = useAuth()
  const [branches, setBranches] = useState<Branch[]>([])
  const selected = sessionStorage.getItem('olgax-branch') ?? ''

  useEffect(() => {
    if (user?.role === 'CLIENT') return
    const load = () => {
      void api.get<Branch[]>('/org/branches').then(({ data }) => {
        if (selected && !data.some(({ id }) => String(id) === selected)) {
          sessionStorage.removeItem('olgax-branch')
          window.location.reload()
        }
        setBranches(data)
      }).catch(() => {})
    }
    load()
    window.addEventListener('olgax-branches-changed', load)
    return () => window.removeEventListener('olgax-branches-changed', load)
  }, [selected, user?.role])

  if (branches.length === 0 || (branches.length === 1 && branches[0].defaultBranch)) return null

  return (
    <label className="flex items-center gap-3 text-sm font-medium text-text">
      Branch
      <select className="rounded-input border border-border bg-surface px-3 py-2"
        value={selected} onChange={(event) => {
          if (event.target.value) sessionStorage.setItem('olgax-branch', event.target.value)
          else sessionStorage.removeItem('olgax-branch')
          window.location.reload()
        }}>
        <option value="">All permitted branches</option>
        {branches.map((branch) => <option key={branch.id} value={branch.id}>
          {branch.name}{branch.isActive === false ? ' (closed)' : ''}
        </option>)}
      </select>
    </label>
  )
}
