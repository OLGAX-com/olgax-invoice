/**
 * Shared Axios API client component/module.
 * Purpose: Centralizes API base URL, credentials, and request/response behavior for Module 1 and other backend calls.
 * Props/state: No component props; the module exports a configured shared HTTP client.
 * Backend API: backend API routes.
 */
import axios from 'axios'
import type { AuthResponse } from '../context/auth-context'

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
  const branch = sessionStorage.getItem('olgax-branch')
  if (branch && token && config.url !== '/org/branches') config.headers['X-Branch-Id'] = branch
  return config
})

let refreshRequest: Promise<string> | undefined

api.interceptors.response.use(undefined, async (error: unknown) => {
  if (!axios.isAxiosError(error) || error.response?.status !== 401 || !error.config) throw error
  const config = error.config
  const refreshToken = sessionStorage.getItem('olgax-refresh-token')
  if (!refreshToken || !config.headers.Authorization || config.url?.startsWith('/auth/refresh')
      || config.url?.startsWith('/auth/logout') || config.url?.startsWith('/auth/login')) throw error

  const currentAccess = sessionStorage.getItem('olgax-token')
  if (currentAccess && config.headers.Authorization !== `Bearer ${currentAccess}`) {
    config.headers.Authorization = `Bearer ${currentAccess}`
    return axios.request(config)
  }

  refreshRequest ??= axios.post<AuthResponse>(`${api.defaults.baseURL}/auth/refresh`, { refreshToken })
    .then(({ data }) => {
      if (!data.token || !data.refreshToken || sessionStorage.getItem('olgax-refresh-token') !== refreshToken) {
        throw error
      }
      sessionStorage.setItem('olgax-token', data.token)
      sessionStorage.setItem('olgax-refresh-token', data.refreshToken)
      return data.token
    })
    .finally(() => { refreshRequest = undefined })
  const access = await refreshRequest
  config.headers.Authorization = `Bearer ${access}`
  return axios.request(config)
})

export default api
