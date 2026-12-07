import axios from 'axios'

export function errorMessage(error: unknown): string {
  if (axios.isAxiosError<{ message?: string }>(error)) {
    return error.response?.data?.message ?? error.message
  }
  return error instanceof Error ? error.message : 'Something went wrong. Please try again.'
}

export function getDeviceFingerprint(): string {
  const key = 'olgax-device-fingerprint'
  let fingerprint = localStorage.getItem(key)
  if (!fingerprint) {
    fingerprint = crypto.randomUUID()
    localStorage.setItem(key, fingerprint)
  }
  return fingerprint
}

export function encodeEmbedding(values: number[]): string {
  const buffer = new ArrayBuffer(values.length * Float32Array.BYTES_PER_ELEMENT)
  const view = new DataView(buffer)
  values.forEach((value, index) => view.setFloat32(index * Float32Array.BYTES_PER_ELEMENT, value, false))
  const bytes = new Uint8Array(buffer)
  let binary = ''
  bytes.forEach((byte) => { binary += String.fromCharCode(byte) })
  return btoa(binary)
}

export function simulatedEmbedding(): number[] {
  return Array.from({ length: 64 }, (_, index) => (Math.sin(index * 12.9898) + 1) / 2)
}
