/**
 * Authentication context component/module.
 * Purpose: Owns authenticated-user, session, role, and branch state and exposes login/logout/context operations to consumers.
 * Props/state: No dedicated props contract; state is local to this screen.
 * Backend API: /auth/session endpoints.
 */
import { useCallback, useMemo, useState, type ReactNode } from 'react'
import api from '../lib/axios'
import { AuthContext, type AuthContextValue, type AuthUser, type AuthResponse } from './auth-context'

function readStoredUser(): AuthUser | null {
  if (!sessionStorage.getItem('olgax-token')) {
    sessionStorage.removeItem('olgax-user')
    return null
  }
  const stored = sessionStorage.getItem('olgax-user')
  if (!stored) return null
  try {
    return JSON.parse(stored) as AuthUser
  } catch {
    sessionStorage.removeItem('olgax-user')
    sessionStorage.removeItem('olgax-token')
    return null
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(() => readStoredUser())
  const [token, setToken] = useState<string | null>(() => sessionStorage.getItem('olgax-token'))

  const setSession = useCallback((response: AuthResponse) => {
    if (response.status !== 'SUCCESS' || !response.token) {
      throw new Error('A successful authentication response is required')
    }
    sessionStorage.setItem('olgax-user', JSON.stringify(response.user))
    sessionStorage.setItem('olgax-token', response.token)
    if (response.refreshToken) sessionStorage.setItem('olgax-refresh-token', response.refreshToken)
    else sessionStorage.removeItem('olgax-refresh-token')
    setUser(response.user)
    setToken(response.token)
  }, [])

  const updateUser = useCallback((updatedUser: AuthUser) => {
    sessionStorage.setItem('olgax-user', JSON.stringify(updatedUser))
    setUser(updatedUser)
  }, [])

  const logout = useCallback(() => {
    const refreshToken = sessionStorage.getItem('olgax-refresh-token')
    if (refreshToken) {
      void api.post('/auth/logout', { refreshToken }).catch(() => {})
    }
    sessionStorage.removeItem('olgax-refresh-token')
    sessionStorage.removeItem('olgax-branch')
    sessionStorage.removeItem('olgax-user')
    sessionStorage.removeItem('olgax-token')
    setUser(null)
    setToken(null)
  }, [])

  const value = useMemo<AuthContextValue>(() => ({
    user,
    token,
    setSession,
    updateUser,
    logout,
  }), [user, token, setSession, updateUser, logout])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
