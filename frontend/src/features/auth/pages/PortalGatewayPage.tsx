import { Badge, Button, SectionHeading } from '../../../components/ui'

export function PortalGatewayPage() {
  return (
    <main className="min-h-screen bg-canvas flex items-center justify-center p-5">
      <section className="w-full max-w-4xl">
        <div className="mb-8 text-center">
          <img
            src="/olgax-logo.png"
            alt="Olgax Logo"
            className="mx-auto mb-4 h-10 w-10 object-contain rounded-input"
          />
          <SectionHeading
            title="Welcome to Olgax Invoice"
            subtitle="Choose a portal to continue."
          />
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-6 max-w-4xl mx-auto">
          <article className="flex flex-col rounded-card border border-border bg-surface p-8 shadow-sm">
            <div className="mb-4"><Badge status="neutral" label="ADMIN PORTAL" /></div>
            <h2 className="text-xl font-bold text-text">Admin Portal</h2>
            <p className="mt-2 flex-1 text-sm leading-6 text-muted">
              Manage clients, quotations, invoices, payments, OCR expenses, security audit, and AI cash-flow forecasting.
            </p>
            <Button
              type="button"
              className="mt-6 w-full"
              onClick={() => { window.location.hash = '/admin/login' }}
            >
              Enter Admin Portal
            </Button>
          </article>
          <article className="flex flex-col rounded-card border border-border bg-surface p-8 shadow-sm">
            <div className="mb-4"><Badge status="success" label="CLIENT PORTAL" /></div>
            <h2 className="text-xl font-bold text-text">Client Portal</h2>
            <p className="mt-2 flex-1 text-sm leading-6 text-muted">
              View your invoices, pay online securely, download PDFs, and ask the AI Billing Assistant.
            </p>
            <Button
              type="button"
              variant="secondary"
              className="mt-6 w-full"
              onClick={() => { window.location.hash = '/portal/login' }}
            >
              Enter Client Portal
            </Button>
          </article>
        </div>
      </section>
    </main>
  )
}
