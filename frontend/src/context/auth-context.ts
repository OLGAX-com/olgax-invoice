import { createContext } from 'react'

export interface AuthUser {
  id: number
  fullName: string
  email: string
  phone: string | null
  role: 'ADMIN' | 'MANAGER' | 'STAFF' | 'CLIENT'
  organizationId: number
  organizationName: string
  currency: string | null
  faceEnrolled: boolean
}

export interface AuthResponse {
  status: 'SUCCESS' | 'FACE_REQUIRED'
  token: string | null
  refreshToken: string | null
  challengeToken: string | null
  user: AuthUser
}

export interface AuthContextValue {
  user: AuthUser | null
  token: string | null
  setSession: (response: AuthResponse) => void
  updateUser: (user: AuthUser) => void
  logout: () => void
}

export const AuthContext = createContext<AuthContextValue | null>(null)
