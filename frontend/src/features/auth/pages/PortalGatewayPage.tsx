/**
 * Portal gateway component/module.
 * Purpose: Routes portal users into the appropriate authenticated destination and preserves the account role selected for entry.
 * Props/state: No dedicated props contract; state is local to this screen.
 * Backend API: /auth and portal routes.
 */
import { Link } from 'react-router-dom'

const adminFeatures = [
  'Invoices & quotations',
  'OCR expense tracking',
  '90-day AI cash-flow forecast',
]

const clientFeatures = [
  'View published invoices & PDFs',
  'Secure online payments',
  'AI billing assistant',
]

export function PortalGatewayPage() {
  return (
    <main className="min-h-screen bg-canvas px-5 py-12 text-text sm:py-16">
      <div className="mx-auto max-w-5xl">
        <header className="mb-12 text-center">
          <img
            src="/olgax-logo.png"
            alt="Olgax lightning logo"
            className="mx-auto mb-5 h-14 w-14 object-contain"
          />
          <p className="text-xs font-bold uppercase tracking-[0.24em] text-primary">OLGAX</p>
          <h1 className="mt-2 text-3xl font-bold tracking-tight text-primary sm:text-4xl">Olgax Invoice</h1>
          <p className="mx-auto mt-3 max-w-2xl text-sm leading-6 text-muted sm:text-base">
            Enterprise Billing, Payments &amp; Financial Intelligence Platform
          </p>
        </header>

        <section className="mx-auto grid max-w-4xl grid-cols-1 gap-8 md:grid-cols-2" aria-label="Choose a portal">
          <article className="flex flex-col overflow-hidden rounded-2xl border border-border border-t-4 border-t-[#062356] bg-white p-8 shadow-[0_16px_45px_rgba(6,35,86,0.10)]">
            <div className="mb-6 flex h-12 w-12 items-center justify-center rounded-xl bg-[#062356]/10 text-[#062356]" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" className="h-6 w-6" stroke="currentColor" strokeWidth="1.8">
                <path d="M4 20V8l8-4 8 4v12M8 20v-6h8v6M8 9h.01M12 9h.01M16 9h.01" strokeLinecap="round" strokeLinejoin="round" />
              </svg>
            </div>
            <p className="text-xs font-bold uppercase tracking-[0.16em] text-primary">Business workspace</p>
            <h2 className="mt-2 text-2xl font-bold text-[#062356]">Admin Portal</h2>
            <p className="mt-2 text-sm leading-6 text-muted">
              Run billing operations and get a clear view of your business finances.
            </p>
            <ul className="my-7 flex-1 space-y-3 text-sm text-text">
              {adminFeatures.map((feature) => (
                <li key={feature} className="flex items-start gap-3">
                  <span className="mt-0.5 font-bold text-[#062356]" aria-hidden="true">✓</span>
                  <span>{feature}</span>
                </li>
              ))}
            </ul>
            <Link
              to="/admin/login"
              className="inline-flex min-h-12 items-center justify-center rounded-lg bg-[#062356] px-5 py-3 text-center text-sm font-semibold text-white transition-colors hover:bg-[#0A3278] focus:outline-none focus:ring-2 focus:ring-[#062356] focus:ring-offset-2"
            >
              Enter Admin Portal <span className="ml-2" aria-hidden="true">→</span>
            </Link>
          </article>

          <article className="flex flex-col overflow-hidden rounded-2xl border border-border border-t-4 border-t-[#FACC15] bg-white p-8 shadow-[0_16px_45px_rgba(6,35,86,0.10)]">
            <div className="mb-6 flex h-12 w-12 items-center justify-center rounded-xl bg-[#FACC15]/25 text-[#062356]" aria-hidden="true">
              <svg viewBox="0 0 24 24" fill="none" className="h-6 w-6" stroke="currentColor" strokeWidth="1.8">
                <path d="M4 5.5A2.5 2.5 0 0 1 6.5 3H20v17H6.5A2.5 2.5 0 0 1 4 17.5v-12ZM4 17.5A2.5 2.5 0 0 1 6.5 15H20M8 7h8M8 10h6" strokeLinecap="round" strokeLinejoin="round" />
              </svg>
            </div>
            <p className="text-xs font-bold uppercase tracking-[0.16em] text-[#927000]">Customer access</p>
            <h2 className="mt-2 text-2xl font-bold text-[#062356]">Client Portal</h2>
            <p className="mt-2 text-sm leading-6 text-muted">
              Access your published billing documents and payment information securely.
            </p>
            <ul className="my-7 flex-1 space-y-3 text-sm text-text">
              {clientFeatures.map((feature) => (
                <li key={feature} className="flex items-start gap-3">
                  <span className="mt-0.5 font-bold text-[#927000]" aria-hidden="true">✓</span>
                  <span>{feature}</span>
                </li>
              ))}
            </ul>
            <Link
              to="/portal/login"
              className="inline-flex min-h-12 items-center justify-center rounded-lg bg-[#FACC15] px-5 py-3 text-center text-sm font-semibold text-[#062356] transition-colors hover:bg-[#EAB308] focus:outline-none focus:ring-2 focus:ring-[#062356] focus:ring-offset-2"
            >
              Enter Client Portal <span className="ml-2" aria-hidden="true">→</span>
            </Link>
          </article>
        </section>
      </div>
    </main>
  )
}
