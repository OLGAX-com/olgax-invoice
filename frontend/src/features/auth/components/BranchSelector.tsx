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
  active?: boolean
  isActive?: boolean
  defaultBranch?: boolean
  isDefault?: boolean
  code?: string | null
}

export function BranchSelector() {
  const { user } = useAuth()
  const [branches, setBranches] = useState<Branch[]>([])
  const [selected, setSelected] = useState(sessionStorage.getItem('olgax-branch') ?? '')

  useEffect(() => {
    if (user?.role === 'CLIENT') return
    const load = () => {
      void api.get<Branch[]>('/org/branches').then(({ data }) => {
        if (selected && !data.some(({ id }) => String(id) === selected)) {
          sessionStorage.removeItem('olgax-branch')
          setSelected('')
        }
        setBranches(data)
      }).catch(() => {})
    }
    load()
    window.addEventListener('olgax-branches-changed', load)
    return () => window.removeEventListener('olgax-branches-changed', load)
  }, [selected, user?.role])

  if (branches.length === 0) return null

  return (
    <div className="flex items-center gap-2">
      <svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="#062356" strokeWidth="1.8" className="h-5 w-5 shrink-0">
        <path d="M20 10c0 5-8 11-8 11S4 15 4 10a8 8 0 1116 0z" />
        <circle cx="12" cy="10" r="2.5" />
      </svg>
      <label className="sr-only" htmlFor="branch-selector">Branch</label>
      <select
        id="branch-selector"
        aria-label="Branch"
        className="min-w-[190px] rounded-lg border border-[#CBD5E1] bg-white px-3 py-1.5 text-sm font-medium text-[#062356] shadow-sm outline-none transition focus:border-[#062356] focus:ring-2 focus:ring-[#062356]/15"
        value={selected}
        onChange={(event) => {
          const value = event.target.value
          setSelected(value)
          if (value) sessionStorage.setItem('olgax-branch', value)
          else sessionStorage.removeItem('olgax-branch')
          window.dispatchEvent(new Event('olgax-branch-changed'))
        }}
      >
        <option value="">All Branches</option>
        {branches.map((branch) => (
          <option key={branch.id} value={branch.id}>
            {branch.name}{branch.isActive === false ? ' (Closed)' : ''}
          </option>
        ))}
      </select>
    </div>
  )
}
