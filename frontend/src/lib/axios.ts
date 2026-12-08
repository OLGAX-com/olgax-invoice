import axios from 'axios'

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080/api',
})

export function apiErrorMessage(error: unknown): string {
  if (axios.isAxiosError<{ message?: string; error?: string }>(error)) {
    return error.response?.data?.message
      || error.response?.data?.error
      || error.message
  }
  return error instanceof Error ? error.message : 'Something went wrong. Please try again.'
}

api.interceptors.request.use((config) => {
  const token = sessionStorage.getItem('olgax-token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

export default api