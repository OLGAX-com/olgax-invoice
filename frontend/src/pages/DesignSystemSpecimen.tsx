/**
 * Design System Specimen component/module.
 * Props are declared by the component types in this module.
 * API integration: no direct HTTP calls are made in this module.
 */
import { useState } from 'react'
import {
  Badge,
  Button,
  Callout,
  DataTable,
  Dialog,
  EmptyState,
  Feedback,
  Input,
  Logo,
  MetricCard,
  NavItem,
  SectionHeading,
  Skeleton,
} from '../components/ui'

const tokens = [
  { name: 'Primary', hex: '#142B4D' },
  { name: 'Sidebar', hex: '#0D1D35' },
  { name: 'Link', hex: '#2458B8' },
  { name: 'Canvas', hex: '#F4F6F9' },
  { name: 'Surface', hex: '#FFFFFF' },
  { name: 'Border', hex: '#DCE3ED' },
  { name: 'Text', hex: '#172B45' },
  { name: 'Muted text', hex: '#627187' },
  { name: 'Success', hex: '#147653' },
  { name: 'Warning', hex: '#905B0B' },
  { name: 'Error', hex: '#B53D3D' },
  { name: 'Disabled', hex: '#E7EBF1' },
  { name: 'Active surface', hex: '#EAF0FA' },
  { name: 'Success tint', hex: '#EAF6F0' },
  { name: 'Warning tint', hex: '#FFF4DF' },
  { name: 'Error tint', hex: '#FDEEEF' },
]

export function DesignSystemSpecimen() {
  const [dialogOpen, setDialogOpen] = useState(false)
  const [activeNavigation, setActiveNavigation] = useState('dashboard')

  return (
    <main className="min-h-screen bg-canvas p-5 text-text sm:p-8">
      <div className="mx-auto max-w-6xl space-y-8">
        <header className="rounded-card bg-sidebar p-6 sm:p-8">
          <Logo />
          <h1 className="mt-7 text-2xl font-bold text-white">Design system specimen</h1>
          <p className="mt-2 max-w-2xl text-sm text-white/75">
            Olgax Invoice foundations and reusable interface components used across authentication,
            billing, payments, intelligence, and the client portal.
          </p>
        </header>

        <section className="space-y-4">
          <SectionHeading title="Color tokens" subtitle="Every brand, text, state, and semantic surface color from tokens.css." />
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4 xl:grid-cols-6">
            {tokens.map((token) => (
              <div key={token.name} className="overflow-hidden rounded-card border border-border bg-surface">
                <div className="h-16 border-b border-border" style={{ backgroundColor: token.hex }} />
                <div className="p-3">
                  <p className="text-sm font-semibold">{token.name}</p>
                  <code className="text-xs text-muted">{token.hex}</code>
                </div>
              </div>
            ))}
          </div>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            {[
              ['Sidebar width', '232px'],
              ['Control height', '45px'],
              ['Card radius', '12px'],
              ['Input radius', '8px'],
            ].map(([label, value]) => (
              <div key={label} className="rounded-card border border-border bg-surface p-4">
                <p className="text-xs font-medium uppercase tracking-wide text-muted">{label}</p>
                <p className="mt-1 text-lg font-semibold">{value}</p>
              </div>
            ))}
          </div>
          <p className="text-sm text-muted">Typography: Inter, system-ui, sans-serif.</p>
        </section>

        <section className="space-y-4">
          <SectionHeading title="Buttons and badges" subtitle="Primary, secondary, destructive, invite, and semantic states." />
          <div className="flex flex-wrap gap-3 rounded-card border border-border bg-surface p-5">
            <Button>Primary action</Button>
            <Button variant="secondary">Secondary action</Button>
            <Button variant="destructive">Destructive action</Button>
            <Button variant="invite">Invite member</Button>
            <Badge status="success" label="Paid" />
            <Badge status="warning" label="Review" />
            <Badge status="error" label="Overdue" />
            <Badge status="neutral" label="Draft" />
          </div>
        </section>

        <section className="space-y-4">
          <SectionHeading title="Inputs and metric cards" subtitle="Form controls and compact financial summaries." />
          <div className="grid gap-4 rounded-card border border-border bg-surface p-5 md:grid-cols-3">
            <Input label="Organization name" defaultValue="LogiCore Solutions" helperText="Shown on invoices and reports." />
            <Input label="Contact email" type="email" placeholder="billing@example.com" />
            <Input label="Tax ID" defaultValue="LC-2048-015" />
          </div>
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
            <MetricCard label="Total revenue" value="$48,250" context="Year to date" />
            <MetricCard label="Outstanding" value="$7,840" context="12 open invoices" />
            <MetricCard label="Monthly expenses" value="$3,260" context="Current month" />
            <MetricCard label="Forecast growth" value="12.4%" context="Next 90 days" />
          </div>
        </section>

        <section className="space-y-4">
          <SectionHeading title="Tables and callouts" subtitle="Structured records and contextual messages." />
          <DataTable headers={['Invoice', 'Client', 'Status', 'Balance']}>
            <tr>
              <td className="px-4 py-3 font-medium">INV-2048-015</td>
              <td className="px-4 py-3">Acme Corp</td>
              <td className="px-4 py-3"><Badge status="warning" label="Partially paid" /></td>
              <td className="px-4 py-3">$328.00</td>
            </tr>
          </DataTable>
          <div className="grid gap-3 md:grid-cols-2">
            <Callout title="Information">Reports and projections are scoped to your organization.</Callout>
            <Callout variant="warning" title="Action required">One receipt needs a manual review before approval.</Callout>
          </div>
          <div className="grid gap-3 md:grid-cols-2">
            <Feedback type="success" message="Organization settings saved." />
            <Feedback type="error" message="The invoice could not be sent." />
          </div>
        </section>

        <section className="space-y-4">
          <SectionHeading title="Navigation, empty states, and loading" subtitle="Reusable composition for workspace shells and data screens." />
          <div className="grid gap-4 lg:grid-cols-2">
            <div className="space-y-2 rounded-card bg-sidebar p-4">
              <Logo />
              <NavItem label="Dashboard" active={activeNavigation === 'dashboard'}
                onClick={() => setActiveNavigation('dashboard')} />
              <NavItem label="Invoices" active={activeNavigation === 'invoices'}
                onClick={() => setActiveNavigation('invoices')} />
            </div>
            <EmptyState title="No records found" description="Create your first invoice to see billing activity here."
              action={<Button>Create invoice</Button>} />
          </div>
          <div className="space-y-2 rounded-card border border-border bg-surface p-5">
            <Skeleton className="h-4 w-1/3" />
            <Skeleton className="h-8 w-2/3" />
            <Skeleton className="h-4 w-full" />
          </div>
        </section>

        <section className="space-y-4 rounded-card border border-border bg-surface p-5">
          <SectionHeading title="Dialogs and section headings"
            subtitle="Modal interactions are built on the shared Dialog component."
            action={<Button onClick={() => setDialogOpen(true)}>Open specimen dialog</Button>} />
        </section>
      </div>
      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}
        title="Reusable dialog" description="Dialogs are used for focused confirmation and data-entry workflows.">
        <div className="space-y-4">
          <p className="text-sm text-muted">The component supports keyboard-friendly controls and a dismiss action.</p>
          <Button variant="secondary" onClick={() => setDialogOpen(false)}>Close dialog</Button>
        </div>
      </Dialog>
    </main>
  )
}