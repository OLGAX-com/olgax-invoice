/**
 * Client registration component/module.
 * Purpose: Collects client account details and completes the invited or direct client enrollment flow.
 * Props/state: No dedicated props contract; state is local to this screen.
 * Backend API: /auth/register-client.
 */
import { useRef, useState, type ClipboardEvent, type FormEvent, type KeyboardEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Button, Feedback, Input } from '../../../components/ui'
import type { AuthResponse } from '../../../context/auth-context'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { errorMessage } from '../utils'

interface RegistrationResponse {
  status: 'OTP_REQUIRED'
  email: string
  message: string
}

export function ClientRegisterPage() {
  const { setSession } = useAuth()
  const navigate = useNavigate()
  const [form, setForm] = useState({ fullName: '', email: '', password: '', companyName: '' })
  const [otpEmail, setOtpEmail] = useState('')
  const [otp, setOtp] = useState<string[]>(Array(6).fill(''))
  const otpInputs = useRef<Array<HTMLInputElement | null>>([])
  const [otpStep, setOtpStep] = useState(false)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [loading, setLoading] = useState(false)

  const register = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setMessage('')
    setLoading(true)
    try {
      const { data } = await api.post<RegistrationResponse>('/auth/register-client', form)
      setOtpEmail(data.email)
      setOtp(Array(6).fill(''))
      setOtpStep(true)
      setMessage(data.message)
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }

  const verify = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setMessage('')
    setLoading(true)
    try {
      const { data } = await api.post<AuthResponse>('/auth/verify-email-otp', {
        email: otpEmail,
        otp: otp.join(''),
        role: 'CLIENT',
      })
      setSession(data)
      navigate('/portal')
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }

  const resendOtp = async () => {
    setError('')
    setMessage('')
    setLoading(true)
    try {
      const { data } = await api.post<RegistrationResponse>('/auth/resend-otp', {
        email: otpEmail,
        role: 'CLIENT',
      })
      setOtp(Array(6).fill(''))
      setMessage(data.message)
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setLoading(false)
    }
  }

  const updateDigit = (index: number, value: string) => {
    const digits = [...otp]
    digits[index] = value.replace(/\D/g, '').slice(-1)
    setOtp(digits)
    if (digits[index] && index < 5) otpInputs.current[index + 1]?.focus()
  }

  const pasteOtp = (event: ClipboardEvent<HTMLInputElement>) => {
    event.preventDefault()
    const digits = event.clipboardData.getData('text').replace(/\D/g, '').slice(0, 6)
    setOtp(Array.from({ length: 6 }, (_, index) => digits[index] ?? ''))
    otpInputs.current[Math.min(digits.length, 5)]?.focus()
  }

  const handleOtpKeyDown = (index: number, event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === 'Backspace' && !otp[index] && index > 0) otpInputs.current[index - 1]?.focus()
  }

  return (
    <main className="min-h-screen bg-canvas flex items-center justify-center p-5">
      <section className="w-full max-w-xl rounded-card border border-border border-t-4 border-t-accent bg-surface p-8 shadow-lg">
        <div className="mb-6 text-center">
          <img src="/olgax-logo.png" alt="Olgax Logo" className="mx-auto mb-4 h-10 w-10 object-contain" />
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-primary">Client portal</p>
          <h1 className="mt-2 text-2xl font-bold text-text">
            {otpStep ? 'Verify your email' : 'Create your client account'}
          </h1>
          <p className="mt-1 text-sm text-muted">
            {otpStep ? `Enter the 6-digit code sent to ${otpEmail}.` : 'Create a secure account to access your invoices and payments.'}
          </p>
        </div>

        {otpStep ? (
          <form className="space-y-5" onSubmit={(event) => void verify(event)}>
            <div className="flex flex-col items-center">
              <p className="mb-3 text-center text-sm font-medium text-text">6-digit verification code</p>
              <div className="flex justify-center gap-2.5 sm:gap-3" role="group" aria-label="6-digit verification code">
                {otp.map((digit, index) => (
                  <div key={index} className="w-12 shrink-0">
                    <Input
                      ref={(element) => { otpInputs.current[index] = element }}
                      label={`Verification code digit ${index + 1}`}
                      labelClassName="sr-only"
                      type="text"
                      inputMode="numeric"
                      autoComplete={index === 0 ? 'one-time-code' : 'off'}
                      pattern="[0-9]"
                      maxLength={1}
                      required
                      autoFocus={index === 0}
                      value={digit}
                      style={{ width: 48, height: 48 }}
                      className="p-0 text-center text-lg font-semibold"
                      onChange={(event) => updateDigit(index, event.target.value)}
                      onKeyDown={(event) => handleOtpKeyDown(index, event)}
                      onPaste={pasteOtp}
                    />
                  </div>
                ))}
              </div>
            </div>
            {error && <Feedback type="error" message={error} />}
            {message && <Feedback type="success" message={message} />}
            <Button type="submit" className="w-full" variant="accent" isLoading={loading}
              disabled={otp.some((digit) => !digit)} loadingText="Verifying code...">
              Verify email and enter portal
            </Button>
            <Button type="button" className="w-full" variant="secondary" isLoading={loading}
              loadingText="Sending code..." onClick={() => void resendOtp()}>
              Resend OTP
            </Button>
          </form>
        ) : (
          <form className="space-y-4" onSubmit={(event) => void register(event)}>
            <Input label="Full name" autoComplete="name" required maxLength={200} value={form.fullName}
              onChange={(event) => setForm({ ...form, fullName: event.target.value })} />
            <Input label="Company name" autoComplete="organization" required maxLength={200} value={form.companyName}
              onChange={(event) => setForm({ ...form, companyName: event.target.value })} />
            <Input label="Email address" type="email" autoComplete="email" required maxLength={255} value={form.email}
              onChange={(event) => setForm({ ...form, email: event.target.value })} />
            <Input label="Password" type="password" autoComplete="new-password" required minLength={12} maxLength={72}
              helperText="Use at least 12 characters." value={form.password}
              onChange={(event) => setForm({ ...form, password: event.target.value })} />
            {error && <Feedback type="error" message={error} />}
            <Button type="submit" className="w-full" variant="accent" isLoading={loading} loadingText="Creating account...">
              Create client account
            </Button>
          </form>
        )}

        <p className="mt-6 text-center text-sm text-muted">
          Already have an account? <Link to="/portal/login" className="font-semibold text-primary hover:underline">Client portal sign in</Link>
        </p>
      </section>
    </main>
  )
}
