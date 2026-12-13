import { apiErrorMessage } from '../../lib/axios'

export function billingErrorMessage(error: unknown): string {
  return apiErrorMessage(error)
}

export function money(value: number | string | null | undefined, currency = 'USD'): string {
  const amount = Number(value ?? 0)
  return new Intl.NumberFormat(undefined, { style: 'currency', currency }).format(Number.isFinite(amount) ? amount : 0)
}

export function clientOption(name: string, id: number): string {
  return `${name} (#${id})`
}

export function clientIdFromOption(value: string): number | null {
  const match = value.match(/\(#(\d+)\)$/)
  return match ? Number(match[1]) : null
}

export function navigateTo(path: string) {
  window.location.hash = path
}
