import { useEffect, useState } from 'react'
import { AppShell } from './components/layout/AppShell'
import { AuthProvider } from './context/AuthContext'
import { useAuth } from './context/useAuth'
import { ForgotPasswordPage } from './features/auth/pages/ForgotPasswordPage'
import { LoginPage } from './features/auth/pages/LoginPage'
import { OrganizationSettingsPage } from './features/auth/pages/OrganizationSettingsPage'
import { RegisterPage } from './features/auth/pages/RegisterPage'
import { SecurityAuditPage } from './features/auth/pages/SecurityAuditPage'
import { UserProfilePage } from './features/auth/pages/UserProfilePage'
import { ClientDetailPage } from './features/billing/pages/ClientDetailPage'
import { ClientsPage } from './features/billing/pages/ClientsPage'
import { InvoiceBuilderPage } from './features/billing/pages/InvoiceBuilderPage'
import { InvoicesPage } from './features/billing/pages/InvoicesPage'
import { PricingCatalogPage } from './features/billing/pages/PricingCatalogPage'
import { QuotationsPage } from './features/billing/pages/QuotationsPage'

const publicPaths = ['/login', '/register', '/forgot-password']

function currentPath() {
  const path = window.location.hash.slice(1).split('?')[0]
  return path || '/login'
}

function Workspace() {
  const { user, logout } = useAuth()
  const [path, setPath] = useState(currentPath)

  useEffect(() => {
    const updatePath = () => setPath(currentPath())
    window.addEventListener('hashchange', updatePath)
    return () => window.removeEventListener('hashchange', updatePath)
  }, [])

  useEffect(() => {
    if (!user && !publicPaths.includes(path)) window.location.hash = '/login'
    if (user && publicPaths.includes(path)) window.location.hash = '/profile'
    if (user?.role === 'CLIENT' && path !== '/profile') window.location.hash = '/profile'
  }, [path, user])

  if (!user) {
    if (path === '/register') return <RegisterPage />
    if (path === '/forgot-password') return <ForgotPasswordPage />
    return <LoginPage />
  }

  const navigate = (nextPath: string) => {
    if (nextPath === '/logout') {
      logout()
      window.location.hash = '/login'
      return
    }
    window.location.hash = nextPath
  }
  const menus = [
    { id: 'profile', label: 'User profile', path: '/profile' },
    { id: 'clients', label: 'Clients', path: '/clients' },
    { id: 'pricing', label: 'Pricing catalog', path: '/pricing' },
    { id: 'quotations', label: 'Quotations', path: '/quotations' },
    { id: 'invoices', label: 'Invoices', path: '/invoices' },
    { id: 'organization', label: 'Organization settings', path: '/organization' },
    { id: 'audit', label: 'Security audit', path: '/security-audit' },
    { id: 'logout', label: 'Sign out', path: '/logout' },
  ]
  const visibleMenus = user.role === 'CLIENT'
    ? menus.filter((item) => item.path === '/profile' || item.path === '/logout')
    : menus
  const clientDetail = path.match(/^\/clients\/(\d+)$/)

  let page = <UserProfilePage />
  if (path === '/organization') page = <OrganizationSettingsPage />
  if (path === '/security-audit') page = <SecurityAuditPage />
  if (path === '/clients') page = <ClientsPage />
  if (clientDetail) page = <ClientDetailPage clientId={Number(clientDetail[1])} />
  if (path === '/pricing') page = <PricingCatalogPage />
  if (path === '/quotations') page = <QuotationsPage />
  if (path === '/invoices') page = <InvoicesPage />
  if (path === '/invoices/new') page = <InvoiceBuilderPage />

  return <AppShell menus={visibleMenus} activePath={clientDetail ? '/clients' : path} onNavigate={navigate}>{page}</AppShell>
}

function App() {
  return <AuthProvider><Workspace /></AuthProvider>
}

export default App
