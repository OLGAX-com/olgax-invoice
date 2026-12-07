import axios from 'axios'

export function billingErrorMessage(error: unknown): string {
  if (axios.isAxiosError<{ message?: string }>(error)) {
    return error.response?.data?.message ?? error.message
  }
  return error instanceof Error ? error.message : 'Something went wrong. Please try again.'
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
