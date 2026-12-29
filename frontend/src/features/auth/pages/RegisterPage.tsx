/**
 * Organization registration component/module.
 * Purpose: Collects administrator registration data and submits organization/account creation requests.
 * Props/state: No dedicated props contract; state is local to this screen.
 * Backend API: /auth/register.
 */
import { useRef, useState, type ClipboardEvent, type KeyboardEvent, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Button, Feedback, Input } from '../../../components/ui'
import type { AuthResponse } from '../../../context/auth-context'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { errorMessage } from '../utils'

interface OtpRequiredResponse {
  status: 'OTP_REQUIRED'
  email: string
  message: string
}

type RegistrationSuccessResponse = Omit<AuthResponse, 'status'> & { status: 'SUCCESS' }
type RegistrationResponse = OtpRequiredResponse | RegistrationSuccessResponse

export function RegisterPage() {
  const { setSession } = useAuth()
  const navigate = useNavigate()
  const [verificationEmail] = useState(
    () => new URLSearchParams(window.location.search).get('verifyEmail') ?? '',
  )
  const [form, setForm] = useState({
    organizationName: '',
    fullName: '',
    email: verificationEmail,
    password: '',
    phone: '',
    currency: 'USD',
  })
  const [otpEmail, setOtpEmail] = useState(verificationEmail)
  const [otp, setOtp] = useState<string[]>(Array(6).fill(''))
  const otpInputs = useRef<Array<HTMLInputElement | null>>([])
  const [isOtpStep, setIsOtpStep] = useState(Boolean(verificationEmail))
  const [error, setError] = useState('')
  const [success, setSuccess] = useState('')
  const [isLoading, setIsLoading] = useState(false)
  const [isResending, setIsResending] = useState(false)

  const update = (field: keyof typeof form) => (value: string) => {
    setForm((current) => ({ ...current, [field]: value }))
  }

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setSuccess('')
    setIsLoading(true)
    try {
      const { data } = await api.post<RegistrationResponse>('/auth/register', form)
      if (data.status === 'SUCCESS') {
        setSession(data)
        navigate('/admin/dashboard')
        return
      }
      setOtpEmail(data.email)
      setOtp(Array(6).fill(''))
      setIsOtpStep(true)
      setSuccess(data.message)
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const verifyOtp = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setSuccess('')
    setIsLoading(true)
    try {
      const response = await api.post<AuthResponse>('/auth/verify-email-otp', {
        email: otpEmail,
        otp: otp.join(''),
        role: 'ADMIN',
      })
      setSession(response.data)
      navigate('/admin/dashboard')
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const resendOtp = async () => {
    setError('')
    setSuccess('')
    setIsResending(true)
    try {
      const response = await api.post<OtpRequiredResponse>('/auth/resend-otp', {
        email: otpEmail,
      })
      setSuccess(response.data.message)
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsResending(false)
    }
  }

  const updateOtpDigit = (index: number, value: string) => {
    const digit = value.replace(/\D/g, '').slice(-1)
    const digits = [...otp]
    digits[index] = digit
    setOtp(digits)
    if (digit && index < 5) otpInputs.current[index + 1]?.focus()
  }

  const pasteOtp = (event: ClipboardEvent<HTMLInputElement>) => {
    event.preventDefault()
    const pastedDigits = event.clipboardData.getData('text').replace(/\D/g, '').slice(0, 6)
    setOtp(Array.from({ length: 6 }, (_, index) => pastedDigits[index] ?? ''))
    otpInputs.current[Math.min(pastedDigits.length, 5)]?.focus()
  }

  const handleOtpKeyDown = (index: number, event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === 'Backspace' && !otp[index] && index > 0) {
      otpInputs.current[index - 1]?.focus()
    }
  }

  return (
    <main className="min-h-screen bg-canvas flex items-center justify-center p-5">
      <section className="w-full max-w-xl rounded-card border border-border bg-surface p-8 shadow-sm">
        <div className="mb-6">
          <img src="/olgax-logo.png" alt="Olgax Logo" className="mb-4 h-8 w-8 object-contain rounded-input" />
          <h1 className="text-2xl font-bold text-text">
            {isOtpStep ? 'Verify your email address' : 'Create your organization'}
          </h1>
          <p className="mt-1 text-sm text-muted">
            {isOtpStep
              ? `Enter the 6-digit code sent to ${otpEmail}.`
              : 'Set up your organization and administrator account.'}
          </p>
        </div>

        {isOtpStep ? (
          <form className="space-y-4" onSubmit={verifyOtp}>
            <div className="flex flex-col items-center">
              <p className="mb-2 text-center text-sm font-medium text-text">6-digit verification code</p>
              <div className="flex justify-center gap-2.5 sm:gap-3 w-full" role="group" aria-label="6-digit verification code">
                {Array.from({ length: 6 }, (_, index) => (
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
                      value={otp[index]}
                      style={{ width: 48, height: 48 }}
                      className="p-0 text-center text-lg font-semibold"
                      onChange={(event) => updateOtpDigit(index, event.target.value)}
                      onKeyDown={(event) => handleOtpKeyDown(index, event)}
                      onPaste={pasteOtp}
                    />
                  </div>
                ))}
              </div>
            </div>
            {error && <Feedback type="error" message={error} />}
            {success && <Feedback type="success" message={success} />}
            <Button
              type="submit"
              className="w-full"
              isLoading={isLoading}
              disabled={otp.some((digit) => !digit)}
              loadingText="Verifying code..."
            >
              Verify &amp; Activate Account
            </Button>
            <Button
              type="button"
              variant="secondary"
              className="w-full"
              isLoading={isResending}
              loadingText="Sending code..."
              onClick={resendOtp}
            >
              Resend OTP
            </Button>
            <Button
              type="button"
              variant="secondary"
              className="w-full"
              onClick={() => {
                setIsOtpStep(false)
                setError('')
                setSuccess('')
              }}
            >
              Back to registration
            </Button>
          </form>
        ) : (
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
        )}

        <p className="mt-5 text-center text-sm text-muted">
          Already registered? <Link to="/admin/login" className="font-medium text-link hover:underline">Sign in</Link>
        </p>
      </section>
    </main>
  )
}
