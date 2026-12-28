/**
 * Login component/module.
 * Purpose: Collects credentials and optional account context, submits authentication requests, and transitions to the application or security challenge.
 * Props/state: No dedicated props contract; state is local to this screen.
 * Backend API: /auth/login and related session endpoints.
 */
import { useState, type FormEvent } from 'react'
import { Badge, Button, Feedback, Input } from '../../../components/ui'
import type { AuthResponse } from '../../../context/auth-context'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { FaceVerificationModal } from '../components/FaceVerificationModal'
import { errorMessage, getDeviceFingerprint } from '../utils'

interface LoginPageProps {
  portalRole: 'ADMIN' | 'CLIENT' | 'MANAGER'
}

export function LoginPage({ portalRole }: LoginPageProps) {
  const { setSession } = useAuth()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [challengeToken, setChallengeToken] = useState('')
  const [faceOpen, setFaceOpen] = useState(false)
  const [isLoading, setIsLoading] = useState(false)
  const [error, setError] = useState('')
  const [requiresEmailVerification, setRequiresEmailVerification] = useState(false)

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setRequiresEmailVerification(false)
    setIsLoading(true)
    try {
      const response = await api.post<AuthResponse>('/auth/login', {
        email,
        password,
        role: portalRole,
        deviceFingerprint: getDeviceFingerprint(),
        deviceName: navigator.userAgent.slice(0, 240),
        location: Intl.DateTimeFormat().resolvedOptions().timeZone,
      })
      if (response.data.status === 'FACE_REQUIRED' && response.data.challengeToken) {
        setChallengeToken(response.data.challengeToken)
        setFaceOpen(true)
      } else {
        setSession(response.data)
      }
    } catch (requestError) {
      const message = errorMessage(requestError)
      setError(message)
      setRequiresEmailVerification(portalRole === 'ADMIN' && message.includes(
        'Please verify your email address with the OTP sent to your inbox before logging in.',
      ))
    } finally {
      setIsLoading(false)
    }
  }

  const completeFaceLogin = (response?: AuthResponse) => {
    if (response) setSession(response)
  }
  const portalName = { ADMIN: 'Admin portal', MANAGER: 'Team portal', CLIENT: 'Client portal' }[portalRole]
  const description = portalRole === 'CLIENT'
    ? 'Sign in to view your invoices and payments'
    : 'Sign in to your organization'

  return (
    <main className="min-h-screen bg-canvas flex items-center justify-center p-5">
      <section className="w-full max-w-md rounded-card border border-border bg-surface p-8 shadow-sm">
        <div className="mb-7">
          <img src="/olgax-logo.png" alt="Olgax Logo" className="mb-4 h-8 w-8 object-contain rounded-input" />
          <h1 className="text-2xl font-bold text-text">{portalName}</h1>
          <p className="mt-1 text-sm text-muted">{description}</p>
        </div>
        <form className="space-y-4" onSubmit={submit}>
          <Input label="Work email" type="email" autoComplete="email" required value={email} onChange={(event) => setEmail(event.target.value)} />
          <Input label="Password" type="password" autoComplete="current-password" required value={password} onChange={(event) => setPassword(event.target.value)} />
          {error && <Feedback type="error" message={error} />}
          {requiresEmailVerification && (
            <Button
              type="button"
              variant="secondary"
              className="w-full"
              onClick={() => {
                window.location.hash = `/register?verifyEmail=${encodeURIComponent(email.trim())}`
              }}
            >
              Verify your email
            </Button>
          )}
          <Button type="submit" className="w-full" isLoading={isLoading} loadingText="Signing in...">Sign in</Button>
        </form>
        <div className="mt-5 flex flex-wrap justify-between gap-3 text-sm text-link">
          <a href={`#/forgot-password?role=${portalRole}`} className="hover:underline">Forgot password?</a>
          {portalRole === 'CLIENT' && <a href="#/portal/register" className="font-semibold hover:underline">New client? Create a client account</a>}
          {portalRole === 'ADMIN' && <a href="#/register" className="hover:underline">Create organization</a>}
          {portalRole === 'ADMIN' && <a href="#/team/login" className="hover:underline">Team sign-in</a>}
        </div>
        <a href="#/" className="mt-5 inline-block text-sm text-link hover:underline">← Back to Portal Selection</a>
      </section>
      <FaceVerificationModal
        open={faceOpen}
        onOpenChange={setFaceOpen}
        challengeToken={challengeToken}
        onComplete={completeFaceLogin}
      />
    </main>
  )
}
