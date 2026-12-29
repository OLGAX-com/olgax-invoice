/**
 * Branch selector component/module.
 * Purpose: Presents available branches and persists the selected branch scope for the current session.
 * Props/state: Component props are declared alongside the component; authentication and branch state are integrated through hooks/context.
 * Backend API: branch and current-context endpoints.
 */
import { useEffect, useRef, useState } from 'react'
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
  const [open, setOpen] = useState(false)
  const containerRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    const handlePointerDown = (event: MouseEvent) => {
      if (!containerRef.current?.contains(event.target as Node)) setOpen(false)
    }
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') setOpen(false)
    }
    document.addEventListener('mousedown', handlePointerDown)
    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('mousedown', handlePointerDown)
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [])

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

  const activeBranch = branches.find((branch) => String(branch.id) === selected)
  const activeLabel = activeBranch?.name ?? 'All Branches'

  const selectBranch = (value: string) => {
    setSelected(value)
    if (value) sessionStorage.setItem('olgax-branch', value)
    else sessionStorage.removeItem('olgax-branch')
    setOpen(false)
    window.location.reload()
  }

  return (
    <div ref={containerRef} className="relative">
      <button
        type="button"
        aria-haspopup="menu"
        aria-expanded={open}
        onClick={() => setOpen((current) => !current)}
        className="flex items-center gap-2.5 rounded-xl border border-[#CBD5E1] bg-white px-3.5 py-2 text-[#062356] shadow-sm transition-all duration-150 hover:border-[#062356] focus:outline-none focus:ring-2 focus:ring-[#FACC15]"
      >
        <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-lg bg-[#062356]/10 text-[#062356]">
          <svg aria-hidden="true" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="h-4 w-4">
            <path d="M20 10c0 5-8 11-8 11S4 15 4 10a8 8 0 1116 0z" />
            <circle cx="12" cy="10" r="2.5" />
          </svg>
        </span>
        <span className="flex min-w-0 flex-col items-start leading-tight">
          <span className="text-[10px] font-semibold uppercase tracking-[0.12em] text-[#64748B]">Branch</span>
          <span className="max-w-48 truncate text-sm font-semibold text-[#0F172A]">{activeLabel}</span>
        </span>
        <svg
          aria-hidden="true"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          className={`h-4 w-4 shrink-0 transition-transform duration-200 ${open ? 'rotate-180' : ''}`}
        >
          <path d="m6 9 6 6 6-6" />
        </svg>
      </button>

      {open && (
        <div role="menu" className="absolute left-0 mt-2 w-64 rounded-xl border border-[#E2E8F0] bg-white py-1.5 shadow-xl z-50">
          <div className="px-3 py-1.5 text-[11px] font-semibold uppercase tracking-wider text-[#64748B]">
            Switch Workspace Branch
          </div>
          <button
            type="button"
            role="menuitem"
            onClick={() => selectBranch('')}
            className={`flex w-full items-center justify-between px-3.5 py-2.5 text-sm transition-colors ${
              selected === '' ? 'bg-[#062356]/5 font-semibold text-[#062356]' : 'text-[#334155] hover:bg-[#F8FAFC]'
            }`}
          >
            <span>All Branches</span>
            {selected === '' && <span aria-hidden="true" className="text-[#062356]">✓</span>}
          </button>
          {branches.map((branch) => {
            const isSelected = selected === String(branch.id)
            const isActive = branch.isActive !== false
            return (
              <button
                type="button"
                role="menuitem"
                key={branch.id}
                onClick={() => selectBranch(String(branch.id))}
                className={`flex w-full items-center justify-between gap-3 px-3.5 py-2.5 text-sm transition-colors ${
                  isSelected ? 'bg-[#062356]/5 font-semibold text-[#062356]' : 'text-[#334155] hover:bg-[#F8FAFC]'
                }`}
              >
                <span className="flex min-w-0 items-center gap-2.5">
                  {isActive ? (
                    <span aria-hidden="true" className="h-2 w-2 shrink-0 rounded-full bg-[#16A34A]" />
                  ) : (
                    <span className="shrink-0 rounded-full bg-[#E2E8F0] px-1.5 py-0.5 text-[10px] font-semibold text-[#64748B]">Closed</span>
                  )}
                  <span className="truncate">{branch.name}</span>
                </span>
                {isSelected && <span aria-hidden="true" className="shrink-0 text-[#062356]">✓</span>}
              </button>
            )
          })}
        </div>
      )}
    </div>
  )
}
