import { useEffect, useState } from 'react'
import { AppShell } from './components/layout/AppShell'
import { AuthProvider } from './context/AuthContext'
import type { AuthUser } from './context/auth-context'
import { useAuth } from './context/useAuth'
import { ForgotPasswordPage } from './features/auth/pages/ForgotPasswordPage'
import { LoginPage } from './features/auth/pages/LoginPage'
import { OrganizationSettingsPage } from './features/auth/pages/OrganizationSettingsPage'
import { PortalGatewayPage } from './features/auth/pages/PortalGatewayPage'
import { RegisterPage } from './features/auth/pages/RegisterPage'
import { SecurityAuditPage } from './features/auth/pages/SecurityAuditPage'
import { UserProfilePage } from './features/auth/pages/UserProfilePage'
import { ClientDetailPage } from './features/billing/pages/ClientDetailPage'
import { ClientsPage } from './features/billing/pages/ClientsPage'
import { InvoiceBuilderPage } from './features/billing/pages/InvoiceBuilderPage'
import { InvoicesPage } from './features/billing/pages/InvoicesPage'
import { PricingCatalogPage } from './features/billing/pages/PricingCatalogPage'
import { QuotationsPage } from './features/billing/pages/QuotationsPage'
import { ClientPortalPage } from './features/intelligence/pages/ClientPortalPage'
import { DashboardPage } from './features/intelligence/pages/DashboardPage'
import { InsightsForecastPage } from './features/intelligence/pages/InsightsForecastPage'
import { NotificationsPage } from './features/intelligence/pages/NotificationsPage'
import { ReportsPage } from './features/intelligence/pages/ReportsPage'
import { ExpensesPage } from './features/payment/pages/ExpensesPage'
import { PaymentAnomaliesPage } from './features/payment/pages/PaymentAnomaliesPage'
import { PaymentsPage } from './features/payment/pages/PaymentsPage'
import { DesignSystemSpecimen } from './pages/DesignSystemSpecimen'

const publicPaths = [
  '/',
  '/login',
  '/admin/login',
  '/staff/login',
  '/portal/login',
  '/register',
  '/forgot-password',
]
const openPaths = [...publicPaths, '/design-system']

const adminPaths = [
  '/admin/dashboard',
  '/dashboard',
  '/clients',
  '/pricing',
  '/quotations',
  '/invoices',
  '/invoices/new',
  '/payments',
  '/payments/anomalies',
  '/expenses',
  '/intelligence/forecast',
  '/reports',
  '/notifications',
  '/settings/organization',
  '/organization',
  '/security-audit',
  '/profile',
]

const staffPaths = [
  '/staff/dashboard',
  '/clients',
  '/quotations',
  '/invoices',
  '/invoices/new',
  '/payments',
  '/expenses',
  '/notifications',
  '/profile',
]

const clientPaths = ['/portal', '/notifications', '/profile']

function currentPath() {
  const path = window.location.hash.slice(1).split('?')[0]
  return path || '/'
}

function homeForRole(role: AuthUser['role']) {
  if (role === 'STAFF') return '/staff/dashboard'
  if (role === 'CLIENT') return '/portal'
  return '/admin/dashboard'
}

function loginForRole(role: AuthUser['role']) {
  if (role === 'STAFF') return '/staff/login'
  if (role === 'CLIENT') return '/portal/login'
  return '/admin/login'
}

function isAllowedPath(role: AuthUser['role'], path: string) {
  const isClientDetail = /^\/clients\/\d+$/.test(path)
  if (role === 'ADMIN' || role === 'MANAGER') return adminPaths.includes(path) || isClientDetail
  if (role === 'STAFF') return staffPaths.includes(path) || isClientDetail
  return clientPaths.includes(path)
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
    if (!user && !openPaths.includes(path)) {
      window.location.hash = '/'
      return
    }
    if (user && publicPaths.includes(path)) {
      window.location.hash = homeForRole(user.role)
      return
    }
    if (user && !isAllowedPath(user.role, path)) {
      window.location.hash = homeForRole(user.role)
    }
  }, [path, user])

  if (!user) {
    if (path === '/design-system') return <DesignSystemSpecimen />
    if (path === '/register') return <RegisterPage />
    if (path === '/forgot-password') return <ForgotPasswordPage />
    if (path === '/admin/login') return <LoginPage portalRole="ADMIN" />
    if (path === '/staff/login') return <LoginPage portalRole="STAFF" />
    if (path === '/portal/login') return <LoginPage portalRole="CLIENT" />
    return <PortalGatewayPage />
  }

  if (!isAllowedPath(user.role, path)) return null

  const navigate = (nextPath: string) => {
    window.location.hash = nextPath
  }

  const signOut = () => {
    const destination = loginForRole(user.role)
    logout()
    window.location.hash = destination
  }

  const adminMenus = [
    { id: 'dashboard', label: 'Dashboard', path: '/admin/dashboard' },
    { id: 'clients', label: 'Clients', path: '/clients' },
    { id: 'pricing', label: 'Pricing catalog', path: '/pricing' },
    { id: 'quotations', label: 'Quotations', path: '/quotations' },
    { id: 'invoices', label: 'Invoices', path: '/invoices' },
    { id: 'payments', label: 'Payments', path: '/payments' },
    { id: 'payment-anomalies', label: 'Payment anomalies', path: '/payments/anomalies' },
    { id: 'expenses', label: 'Expenses', path: '/expenses' },
    { id: 'forecast', label: 'AI Forecast & Insights', path: '/intelligence/forecast' },
    { id: 'reports', label: 'Financial Reports', path: '/reports' },
    { id: 'notifications', label: 'Notifications', path: '/notifications' },
    { id: 'organization', label: 'Organization & Roles', path: '/settings/organization' },
    { id: 'audit', label: 'Security audit', path: '/security-audit' },
    { id: 'profile', label: 'Profile', path: '/profile' },
    { id: 'logout', label: 'Sign out', path: '/logout' },
  ]

  const staffMenus = [
    { id: 'dashboard', label: 'Dashboard', path: '/staff/dashboard' },
    { id: 'clients', label: 'Clients', path: '/clients' },
    { id: 'quotations', label: 'Quotations', path: '/quotations' },
    { id: 'invoices', label: 'Invoices', path: '/invoices' },
    { id: 'payments', label: 'Payments', path: '/payments' },
    { id: 'expenses', label: 'Expenses', path: '/expenses' },
    { id: 'notifications', label: 'Notifications', path: '/notifications' },
    { id: 'profile', label: 'Profile', path: '/profile' },
    { id: 'logout', label: 'Sign out', path: '/logout' },
  ]

  const clientMenus = [
    { id: 'portal', label: 'Client portal', path: '/portal' },
    { id: 'notifications', label: 'Notifications', path: '/notifications' },
    { id: 'profile', label: 'Profile', path: '/profile' },
    { id: 'logout', label: 'Sign out', path: '/logout' },
  ]

  const visibleMenus = user.role === 'CLIENT'
    ? clientMenus
    : user.role === 'STAFF'
      ? staffMenus
      : adminMenus

  const clientDetail = path.match(/^\/clients\/(\d+)$/)
  let page = <UserProfilePage />
  if (path === '/design-system') page = <DesignSystemSpecimen />
  if (path === '/admin/dashboard' || path === '/dashboard' || path === '/staff/dashboard') page = <DashboardPage />
  if (path === '/intelligence/forecast') page = <InsightsForecastPage />
  if (path === '/reports') page = <ReportsPage />
  if (path === '/notifications') page = <NotificationsPage />
  if (path === '/portal') page = <ClientPortalPage />
  if (path === '/settings/organization' || path === '/organization') page = <OrganizationSettingsPage />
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
      : path === '/dashboard'
        ? '/admin/dashboard'
        : path === '/organization'
          ? '/settings/organization'
          : path

  return (
    <AppShell
      menus={visibleMenus}
      activePath={activePath}
      onNavigate={navigate}
      onSignOut={signOut}
    >
      {page}
    </AppShell>
  )
}

function App() {
  return <AuthProvider><Workspace /></AuthProvider>
}

export default App
