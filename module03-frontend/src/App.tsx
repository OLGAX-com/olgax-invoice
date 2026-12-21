
import { useState } from 'react'
import { AppShell } from './components/layout/AppShell'
import { SectionHeading, EmptyState } from './components/ui'
import { PaymentsPage } from './pages/PaymentsPage'
import { PaymentAnomaliesPage } from './pages/PaymentAnomaliesPage'
import { ExpensesPage } from './pages/ExpensesPage'
import { BankSlipsPage } from './pages/BankSlipsPage'
import PaymentRemindersPage from './pages/PaymentRemindersPage';
import OnlineCheckoutPage from './pages/OnlineCheckoutPage';

const menus = [
  {
    id: 'payments',
    label: 'Payments',
    path: '/payments',
  },
  {
    id: 'payment-anomalies',
    label: 'Payment anomalies',
    path: '/payments/anomalies',
  },
  {
    id: 'expenses',
    label: 'Expenses',
    path: '/expenses',
  },
  {
    id: 'bank-slips',
    label: 'Bank slips',
    path: '/bank-slips',
  },
  {
    id: 'reminders',
    label: 'Payment reminders',
    path: '/reminders',
  },
  {
    id: 'checkout',
    label: 'Online checkout',
    path: '/checkout',
  },
]

function App() {
  const [path, setPath] = useState(
      window.location.pathname.startsWith('/payment/')
          ? '/checkout'
          : '/payments',
  );
  const currentPage = menus.find(
      (menu) => menu.path === path
  )

  return (
      <AppShell
          menus={menus}
          activePath={path}
          onNavigate={setPath}
      >

        {path === '/payments' ? (
            <PaymentsPage />
        ) : path === '/payments/anomalies' ? (
            <PaymentAnomaliesPage />
        ) : path === '/expenses' ? (
            <ExpensesPage />
        ) : path === '/bank-slips' ? (
            <BankSlipsPage />
        ) : path === '/reminders' ? (
            <PaymentRemindersPage />
        ) : path === '/checkout' ? (
            <OnlineCheckoutPage />
        ) : (
            <div className="space-y-6">

              <SectionHeading
                  title={currentPage?.label ?? 'Payments'}
                  subtitle="Payments and expenses management."
              />

              <EmptyState
                  title="Module 03"
                  description="Page integration is in progress."
              />

            </div>
        )}

      </AppShell>
  )
}

export default App
