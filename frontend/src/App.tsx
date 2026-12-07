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
import { ExpensesPage } from './features/payment/pages/ExpensesPage'
import { PaymentAnomaliesPage } from './features/payment/pages/PaymentAnomaliesPage'
import { PaymentsPage } from './features/payment/pages/PaymentsPage'
import { ClientPortalPage } from './features/intelligence/pages/ClientPortalPage'
import { DashboardPage } from './features/intelligence/pages/DashboardPage'
import { InsightsForecastPage } from './features/intelligence/pages/InsightsForecastPage'
import { NotificationsPage } from './features/intelligence/pages/NotificationsPage'
import { ReportsPage } from './features/intelligence/pages/ReportsPage'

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
    if (user && publicPaths.includes(path)) window.location.hash = user.role === 'CLIENT' ? '/portal' : '/dashboard'
    if (user?.role === 'CLIENT' && path !== '/portal') window.location.hash = '/portal'
    if (user && user.role !== 'CLIENT' && path === '/portal') window.location.hash = '/dashboard'
    if (user?.role === 'STAFF' && path === '/payments/anomalies') window.location.hash = '/payments'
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
    { id: 'dashboard', label: 'Dashboard', path: '/dashboard' },
    { id: 'forecast', label: 'Cash-flow forecast', path: '/intelligence/forecast' },
    { id: 'reports', label: 'Financial reports', path: '/reports' },
    { id: 'notifications', label: 'Notifications', path: '/notifications' },
    { id: 'profile', label: 'User profile', path: '/profile' },
    { id: 'clients', label: 'Clients', path: '/clients' },
    { id: 'pricing', label: 'Pricing catalog', path: '/pricing' },
    { id: 'quotations', label: 'Quotations', path: '/quotations' },
    { id: 'invoices', label: 'Invoices', path: '/invoices' },
    { id: 'payments', label: 'Payments', path: '/payments' },
    { id: 'payment-anomalies', label: 'Payment anomalies', path: '/payments/anomalies' },
    { id: 'expenses', label: 'Expenses', path: '/expenses' },
    { id: 'organization', label: 'Organization settings', path: '/organization' },
    { id: 'audit', label: 'Security audit', path: '/security-audit' },
    { id: 'logout', label: 'Sign out', path: '/logout' },
  ]
  const visibleMenus = user.role === 'CLIENT'
    ? [
      { id: 'portal', label: 'Client portal', path: '/portal' },
      { id: 'logout', label: 'Sign out', path: '/logout' },
    ]
    : user.role === 'STAFF'
      ? menus.filter((item) => item.path !== '/payments/anomalies')
      : menus
  const clientDetail = path.match(/^\/clients\/(\d+)$/)

  let page = <UserProfilePage />
  if (path === '/dashboard') page = <DashboardPage />
  if (path === '/intelligence/forecast') page = <InsightsForecastPage />
  if (path === '/reports') page = <ReportsPage />
  if (path === '/notifications') page = <NotificationsPage />
  if (path === '/portal') page = <ClientPortalPage />
  if (path === '/organization') page = <OrganizationSettingsPage />
  if (path === '/security-audit') page = <SecurityAuditPage />
  if (path === '/clients') page = <ClientsPage />
  if (clientDetail) page = <ClientDetailPage clientId={Number(clientDetail[1])} />
  if (path === '/pricing') page = <PricingCatalogPage />
  if (path === '/quotations') page = <QuotationsPage />
  if (path === '/invoices') page = <InvoicesPage />
  if (path === '/invoices/new') page = <InvoiceBuilderPage />
  if (path === '/payments') page = <PaymentsPage />
  if (path === '/payments/anomalies') page = <PaymentAnomaliesPage />
  if (path === '/expenses') page = <ExpensesPage />

  const activePath = clientDetail
    ? '/clients'
    : path === '/invoices/new'
      ? '/invoices'
      : path
  return <AppShell menus={visibleMenus} activePath={activePath} onNavigate={navigate}>{page}</AppShell>
}

function App() {
  return <AuthProvider><Workspace /></AuthProvider>
}

export default App
