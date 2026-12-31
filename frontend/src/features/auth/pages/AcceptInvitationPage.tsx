/**
 * Invitation acceptance component/module.
 * Purpose: Validates an invitation and completes account setup for the invited organization or branch user.
 * Props/state: No dedicated props contract; state is local to this screen.
 * Backend API: /invitations and authentication endpoints.
 */
import { useState, type FormEvent } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { Button, Feedback, Input } from '../../../components/ui'
import api from '../../../lib/axios'
import { errorMessage } from '../utils'

export function AcceptInvitationPage() {
  const location = useLocation()
  const navigate = useNavigate()
  const token = new URLSearchParams(location.search).get('token')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [isLoading, setIsLoading] = useState(false)

  const accept = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setIsLoading(true)
    try {
      const { data } = await api.post<{ role: 'CLIENT' | 'MANAGER' }>('/auth/accept-invitation', { token, password })
      navigate(data.role === 'CLIENT' ? '/portal/login' : '/team/login', { replace: true })
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  return (
    <main className="flex min-h-screen items-center justify-center bg-canvas p-5">
      <section className="w-full max-w-md space-y-5 rounded-card border border-border bg-surface p-8">
        <h1 className="text-2xl font-bold">Accept invitation</h1>
        {token ? <form className="space-y-4" onSubmit={accept}>
          <Input label="Choose a password" type="password" autoComplete="new-password" required minLength={12} maxLength={72}
            value={password} onChange={(event) => setPassword(event.target.value)} />
          {error && <Feedback type="error" message={error} />}
          <Button type="submit" className="w-full" isLoading={isLoading}>Accept invitation</Button>
        </form> : <Feedback type="error" message="Open the invitation link shared with you." />}
      </section>
    </main>
  )
}
