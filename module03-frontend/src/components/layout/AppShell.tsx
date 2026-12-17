
import { useState, type ReactNode } from 'react'
import { Logo, NavItem } from '../ui'

interface NavMenu {
  id: string
  label: string
  path: string
}

interface AppShellProps {
  menus: NavMenu[]
  activePath: string
  onNavigate: (path: string) => void
  children: ReactNode
}

export function AppShell({
                           menus,
                           activePath,
                           onNavigate,
                           children,
                         }: AppShellProps) {
  const [mobileOpen, setMobileOpen] = useState(false)

  const handleNav = (path: string) => {
    onNavigate(path)
    setMobileOpen(false)
  }

  const navigation = menus.map((item) => (
      <NavItem
          key={item.id}
          label={item.label}
          active={activePath === item.path}
          onClick={() => handleNav(item.path)}
      />
  ))

  return (
      <div className="min-h-screen flex bg-canvas text-text">

        <aside className="hidden md:flex flex-col w-[232px] shrink-0 bg-sidebar p-4 border-r border-border">
          <div className="py-2 mb-6">
            <Logo />
          </div>

          <nav className="flex flex-col gap-1.5 flex-1">
            {navigation}
          </nav>

          <div className="mt-5 border-t border-white/15 px-2 pt-4">
            <p className="text-sm font-semibold text-white">
              Module 03
            </p>
            <p className="mt-1 text-xs text-white/60">
              Local development
            </p>
          </div>
        </aside>

        {mobileOpen && (
            <div className="fixed inset-0 z-50 md:hidden flex">
              <div
                  className="fixed inset-0 bg-sidebar/60"
                  onClick={() => setMobileOpen(false)}
              />

              <aside
                  role="dialog"
                  className="relative w-[232px] max-w-[80vw] bg-sidebar p-4 flex flex-col z-10"
              >
                <div className="flex items-center justify-between py-2 mb-6">
                  <Logo />

                  <button
                      onClick={() => setMobileOpen(false)}
                      className="text-white p-1.5"
                      aria-label="Close navigation"
                  >
                    ✕
                  </button>
                </div>

                <nav className="flex flex-col gap-1.5">
                  {navigation}
                </nav>
              </aside>
            </div>
        )}

        <div className="flex-1 flex flex-col min-w-0">
          <header className="md:hidden h-14 bg-sidebar px-4 flex items-center justify-between">
            <Logo />

            <button
                onClick={() => setMobileOpen(true)}
                className="text-white p-2"
                aria-label="Open navigation"
            >
              ☰
            </button>
          </header>

          <main className="flex-1 p-6 md:p-8 max-w-7xl w-full mx-auto">
            {children}
          </main>
        </div>

      </div>
  )
}
