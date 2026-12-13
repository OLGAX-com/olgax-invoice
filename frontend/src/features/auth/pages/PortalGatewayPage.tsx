import { Button, SectionHeading } from '../../../components/ui'

const portals = [
  {
    role: 'ADMIN',
    title: 'Admin Portal',
    description: 'Full organization control, security audit, AI cash-flow forecasting, and financial reports.',
    path: '/admin/login',
    action: 'Enter Admin Portal',
  },
  {
    role: 'STAFF',
    title: 'Staff Portal',
    description: 'Manage clients, quotations, invoices, payment collection, and OCR expense receipts.',
    path: '/staff/login',
    action: 'Enter Staff Portal',
  },
  {
    role: 'CLIENT',
    title: 'Client Portal',
    description: 'View your invoices, pay online securely, download PDFs, and ask the AI Billing Assistant.',
    path: '/portal/login',
    action: 'Enter Client Portal',
  },
] as const

export function PortalGatewayPage() {
  return (
    <main className="min-h-screen bg-canvas px-5 py-10 sm:px-8 sm:py-16">
      <div className="mx-auto max-w-6xl">
        <div className="mb-10 flex flex-col items-center text-center">
          <img src="/olgax-logo.png" alt="Olgax Logo" className="mb-5 h-12 w-12 rounded-input object-contain" />
          <p className="mb-2 text-xs font-semibold uppercase tracking-[0.18em] text-link">Olgax Invoice</p>
          <h1 className="text-3xl font-bold text-text sm:text-4xl">Choose your portal</h1>
          <p className="mt-3 max-w-2xl text-sm text-muted sm:text-base">
            Select the workspace that matches your account. Access is restricted to your assigned role.
          </p>
        </div>

        <div className="grid gap-5 lg:grid-cols-3">
          {portals.map((portal) => (
            <section
              key={portal.role}
              className="flex min-h-[280px] flex-col rounded-card border border-border bg-surface p-6 shadow-sm"
            >
              <SectionHeading title={portal.title} subtitle={`${portal.role} workspace`} />
              <p className="mt-5 flex-1 text-sm leading-6 text-muted">{portal.description}</p>
              <Button className="mt-6 w-full" onClick={() => { window.location.hash = portal.path }}>
                {portal.action}
              </Button>
            </section>
          ))}
        </div>
      </div>
    </main>
  )
}
