import { useState, type FormEvent } from 'react'
import { Button, Feedback, Input } from '../../../components/ui'
import type { AuthResponse } from '../../../context/auth-context'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { errorMessage } from '../utils'

export function RegisterPage() {
  const { setSession } = useAuth()
  const [form, setForm] = useState({
    organizationName: '',
    fullName: '',
    email: '',
    password: '',
    phone: '',
    currency: 'USD',
  })
  const [error, setError] = useState('')
  const [isLoading, setIsLoading] = useState(false)

  const update = (field: keyof typeof form) => (value: string) => {
    setForm((current) => ({ ...current, [field]: value }))
  }

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setIsLoading(true)
    try {
      const response = await api.post<AuthResponse>('/auth/register', form)
      setSession(response.data)
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  return (
    <main className="min-h-screen bg-canvas flex items-center justify-center p-5">
      <section className="w-full max-w-xl rounded-card border border-border bg-surface p-8 shadow-sm">
        <div className="mb-6">
          <div className="mb-4 flex h-10 w-10 items-center justify-center rounded-input bg-primary font-bold text-white">O</div>
          <h1 className="text-2xl font-bold text-text">Create your organization</h1>
          <p className="mt-1 text-sm text-muted">Set up your organization and administrator account.</p>
        </div>
        <form className="grid gap-4 sm:grid-cols-2" onSubmit={submit}>
          <Input label="Organization name" required value={form.organizationName} onChange={(event) => update('organizationName')(event.target.value)} />
          <Input label="Administrator name" required autoComplete="name" value={form.fullName} onChange={(event) => update('fullName')(event.target.value)} />
          <Input label="Work email" type="email" required autoComplete="email" value={form.email} onChange={(event) => update('email')(event.target.value)} />
          <Input label="Phone (optional)" type="tel" value={form.phone} onChange={(event) => update('phone')(event.target.value)} />
          <Input label="Password" type="password" required minLength={12} autoComplete="new-password" helperText="Use at least 12 characters." value={form.password} onChange={(event) => update('password')(event.target.value)} />
          <Input label="Currency code" required maxLength={3} value={form.currency} onChange={(event) => update('currency')(event.target.value.toUpperCase())} />
          {error && <div className="sm:col-span-2"><Feedback type="error" message={error} /></div>}
          <div className="sm:col-span-2">
            <Button type="submit" className="w-full" isLoading={isLoading} loadingText="Creating account...">Create account</Button>
          </div>
        </form>
        <p className="mt-5 text-center text-sm text-muted">
          Already registered? <a href="#/login" className="font-medium text-link hover:underline">Sign in</a>
        </p>
      </section>
    </main>
  )
}
