import { useState, type FormEvent } from 'react'
import { Button, Feedback, Input } from '../../../components/ui'
import api from '../../../lib/axios'
import { errorMessage } from '../utils'

export function ForgotPasswordPage() {
  const [email, setEmail] = useState('')
  const initialRole = new URLSearchParams(window.location.hash.split('?')[1] ?? '').get('role')
  const [role, setRole] = useState<'ADMIN' | 'STAFF' | 'CLIENT'>(
    initialRole === 'STAFF' || initialRole === 'CLIENT' ? initialRole : 'ADMIN',
  )
  const [token, setToken] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [resetMode, setResetMode] = useState(false)
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const [isLoading, setIsLoading] = useState(false)

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setMessage('')
    setIsLoading(true)
    try {
      if (!resetMode) {
        const response = await api.post<{ message: string }>('/auth/forgot-password', { email, role })
        setMessage(response.data.message)
        setResetMode(true)
      } else {
        const response = await api.post<{ message: string }>('/auth/reset-password', { email, role, token, newPassword })
        setMessage(response.data.message)
        setResetMode(false)
        setToken('')
        setNewPassword('')
      }
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  return (
    <main className="min-h-screen bg-canvas flex items-center justify-center p-5">
      <section className="w-full max-w-md rounded-card border border-border bg-surface p-8 shadow-sm">
        <h1 className="text-2xl font-bold text-text">{resetMode ? 'Choose a new password' : 'Reset your password'}</h1>
        <p className="mt-1 mb-6 text-sm text-muted">
          {resetMode ? 'Enter the one-time token sent to your email.' : 'We will email a one-time reset token if your account exists.'}
        </p>
        <form className="space-y-4" onSubmit={submit}>
          <fieldset>
            <legend className="mb-2 text-sm font-medium text-text">Account role</legend>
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
          <Input label="Work email" type="email" required autoComplete="email" value={email} onChange={(event) => setEmail(event.target.value)} />
          {resetMode && <>
            <Input label="Reset token" required value={token} onChange={(event) => setToken(event.target.value)} />
            <Input label="New password" type="password" required minLength={12} autoComplete="new-password" value={newPassword} onChange={(event) => setNewPassword(event.target.value)} />
          </>}
          {error && <Feedback type="error" message={error} />}
          {message && <Feedback type="success" message={message} />}
          <Button type="submit" className="w-full" isLoading={isLoading} loadingText="Please wait...">
            {resetMode ? 'Update password' : 'Send reset token'}
          </Button>
        </form>
        <p className="mt-5 text-center text-sm text-muted">
          <a href="#/login" className="font-medium text-link hover:underline">Back to sign in</a>
        </p>
      </section>
    </main>
  )
}
