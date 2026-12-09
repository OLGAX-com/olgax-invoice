import { useState, type FormEvent } from 'react'
import { Button, Feedback, Input } from '../../../components/ui'
import type { AuthResponse } from '../../../context/auth-context'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { FaceVerificationModal } from '../components/FaceVerificationModal'
import { errorMessage, getDeviceFingerprint } from '../utils'

export function LoginPage() {
  const { setSession } = useAuth()
  const [role, setRole] = useState<'ADMIN' | 'STAFF' | 'CLIENT'>('ADMIN')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [challengeToken, setChallengeToken] = useState('')
  const [faceOpen, setFaceOpen] = useState(false)
  const [isLoading, setIsLoading] = useState(false)
  const [error, setError] = useState('')
  const [requiresEmailVerification, setRequiresEmailVerification] = useState(false)

  const fillDemoCredentials = (role: 'Admin' | 'Staff' | 'Client') => {
    const credentials = {
      Admin: { email: 'admin@olgax.com', password: 'Admin@123', accountRole: 'ADMIN' as const },
      Staff: { email: 'staff@olgax.com', password: 'Staff@123', accountRole: 'STAFF' as const },
      Client: { email: 'client@acme.com', password: 'Client@123', accountRole: 'CLIENT' as const },
    }[role]
    localStorage.setItem('olgax-device-fingerprint', `olgax-demo-${role.toLowerCase()}`)
    setEmail(credentials.email)
    setPassword(credentials.password)
    setRole(credentials.accountRole)
    setError('')
    setRequiresEmailVerification(false)
  }

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setRequiresEmailVerification(false)
    setIsLoading(true)
    try {
      const response = await api.post<AuthResponse>('/auth/login', {
        email,
        password,
        role,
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
      setRequiresEmailVerification(message.includes(
        'Please verify your email address with the OTP sent to your inbox before logging in.',
      ))
    } finally {
      setIsLoading(false)
    }
  }

  const completeFaceLogin = (response?: AuthResponse) => {
    if (response) setSession(response)
  }

  return (
    <main className="min-h-screen bg-canvas flex items-center justify-center p-5">
      <section className="w-full max-w-md rounded-card border border-border bg-surface p-8 shadow-sm">
        <div className="mb-7">
          <div className="mb-4 flex h-10 w-10 items-center justify-center rounded-input bg-primary font-bold text-white">O</div>
          <h1 className="text-2xl font-bold text-text">Welcome back</h1>
          <p className="mt-1 text-sm text-muted">Sign in to your Olgax Invoice workspace.</p>
        </div>
        <form className="space-y-4" onSubmit={submit}>
          <fieldset>
            <legend className="mb-2 text-sm font-medium text-text">Sign in as</legend>
            <div className="grid grid-cols-3 gap-2" role="group" aria-label="Select account role">
              {([
                ['ADMIN', 'Admin'],
                ['STAFF', 'Staff'],
                ['CLIENT', 'Client'],
              ] as const).map(([value, label]) => (
                <Button
                  key={value}
                  type="button"
                  variant={role === value ? 'primary' : 'secondary'}
                  aria-pressed={role === value}
                  onClick={() => setRole(value)}
                >
                  {label}
                </Button>
              ))}
            </div>
          </fieldset>
          <div className="space-y-2 rounded-input border border-border bg-canvas p-3">
            <p className="text-xs font-semibold uppercase tracking-wide text-muted">Fill demo credentials</p>
            <div className="flex flex-wrap gap-2">
              <Button type="button" variant="secondary" className="h-9 px-3 text-xs" onClick={() => fillDemoCredentials('Admin')}>Admin</Button>
              <Button type="button" variant="secondary" className="h-9 px-3 text-xs" onClick={() => fillDemoCredentials('Staff')}>Staff</Button>
              <Button type="button" variant="secondary" className="h-9 px-3 text-xs" onClick={() => fillDemoCredentials('Client')}>Client</Button>
            </div>
          </div>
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
          <a href={`#/forgot-password?role=${role}`} className="hover:underline">Forgot password?</a>
          <a href="#/register" className="hover:underline">Create organization</a>
        </div>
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
