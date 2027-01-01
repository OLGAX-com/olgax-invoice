import { apiErrorMessage } from '../../lib/axios'

/** Returns a user-facing message for a billing API error. */
export function billingErrorMessage(error: unknown): string {
  return apiErrorMessage(error)
}

/** Formats a numeric amount using the supplied currency. */
export function money(value: number | string | null | undefined, currency = 'USD'): string {
  const amount = Number(value ?? 0)
  return new Intl.NumberFormat(undefined, { style: 'currency', currency }).format(Number.isFinite(amount) ? amount : 0)
}

/** Builds the label used for a client select option. */
export function clientOption(name: string, id: number): string {
  return `${name} (#${id})`
}

/** Extracts a client ID from a formatted select option. */
export function clientIdFromOption(value: string): number | null {
  const match = value.match(/\(#(\d+)\)$/)
  return match ? Number(match[1]) : null
}

