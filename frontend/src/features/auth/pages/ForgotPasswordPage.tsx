import { useRef, useState, type ClipboardEvent, type FormEvent, type KeyboardEvent } from 'react'
import { Button, Feedback, Input } from '../../../components/ui'
import api from '../../../lib/axios'
import { errorMessage } from '../utils'

type AccountRole = 'ADMIN' | 'CLIENT'
type ResetStep = 1 | 2 | 3

export function ForgotPasswordPage() {
  const [email, setEmail] = useState('')
  const initialRole = new URLSearchParams(window.location.hash.split('?')[1] ?? '').get('role')
  const [role, setRole] = useState<AccountRole>(
    initialRole === 'CLIENT' ? 'CLIENT' : 'ADMIN',
  )
  const [step, setStep] = useState<ResetStep>(1)
  const [otp, setOtp] = useState<string[]>(Array(6).fill(''))
  const otpInputs = useRef<Array<HTMLInputElement | null>>([])
  const [newPassword, setNewPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const [isLoading, setIsLoading] = useState(false)
  const [isResending, setIsResending] = useState(false)

  const requestOtp = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setMessage('')
    setIsLoading(true)
    try {
      const response = await api.post<{ message: string }>('/auth/forgot-password', { email, role })
      setOtp(Array(6).fill(''))
      setMessage(response.data.message)
      setStep(2)
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const verifyOtp = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setMessage('')
    setIsLoading(true)
    try {
      const response = await api.post<{ valid: boolean; message: string }>('/auth/verify-reset-otp', {
        email,
        role,
        otp: otp.join(''),
      })
      if (!response.data.valid) {
        setError('The verification code is invalid or expired.')
        return
      }
      setMessage(response.data.message)
      setStep(3)
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const resendOtp = async () => {
    setError('')
    setMessage('')
    setIsResending(true)
    try {
      const response = await api.post<{ message: string }>('/auth/forgot-password', { email, role })
      setOtp(Array(6).fill(''))
      setMessage(response.data.message)
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsResending(false)
    }
  }

  const updatePassword = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setMessage('')
    if (newPassword !== confirmPassword) {
      setError('The passwords do not match.')
      return
    }
    setIsLoading(true)
    try {
      const response = await api.post<{ message: string }>('/auth/reset-password', {
        email,
        role,
        otp: otp.join(''),
        newPassword,
      })
      setMessage(response.data.message)
      window.location.hash = role === 'CLIENT' ? '/portal/login' : '/admin/login'
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsLoading(false)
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
      <section className="w-full max-w-md rounded-card border border-border bg-surface p-8 shadow-sm">
        <div className="mb-6">
          <img src="/olgax-logo.png" alt="Olgax Logo" className="mb-4 h-8 w-8 object-contain rounded-input" />
          <p className="mb-2 text-xs font-semibold uppercase tracking-wide text-muted">Password recovery · Step {step} of 3</p>
          <h1 className="text-2xl font-bold text-text">
            {step === 1 ? 'Reset your password' : step === 2 ? 'Verify your email' : 'Set a new password'}
          </h1>
          <p className="mt-1 text-sm text-muted">
            {step === 1
              ? 'Select your account role and we will send a 6-digit OTP to your work email.'
              : step === 2
                ? `Enter the 6-digit code sent to ${email}.`
                : 'Choose a new password for your account.'}
          </p>
        </div>

        {step === 1 && (
          <form className="space-y-4" onSubmit={requestOtp}>
            <fieldset>
              <legend className="mb-2 text-sm font-medium text-text">Account role</legend>
              <div className="grid grid-cols-2 gap-2" role="group" aria-label="Select account role">
                {([
                  ['ADMIN', 'Admin'],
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
            <Input
              label="Work email"
              type="email"
              required
              autoComplete="email"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
            />
            {error && <Feedback type="error" message={error} />}
            {message && <Feedback type="success" message={message} />}
            <Button type="submit" className="w-full" isLoading={isLoading} loadingText="Sending code...">
              Send OTP
            </Button>
          </form>
        )}

        {step === 2 && (
          <form className="space-y-4" onSubmit={verifyOtp}>
            <div className="flex flex-col items-center">
              <p className="mb-2 text-center text-sm font-medium text-text">6-digit verification code</p>
              <div className="flex justify-center gap-2.5 w-full sm:gap-3" role="group" aria-label="6-digit verification code">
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
            {message && <Feedback type="success" message={message} />}
            <Button
              type="submit"
              className="w-full"
              isLoading={isLoading}
              disabled={otp.some((digit) => !digit)}
              loadingText="Verifying code..."
            >
              Verify OTP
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
                setError('')
                setMessage('')
                setStep(1)
              }}
            >
              Change email or role
            </Button>
          </form>
        )}

        {step === 3 && (
          <form className="space-y-4" onSubmit={updatePassword}>
            <Input
              label="New password"
              type="password"
              required
              minLength={12}
              maxLength={72}
              autoComplete="new-password"
              helperText="Use at least 12 characters."
              value={newPassword}
              onChange={(event) => setNewPassword(event.target.value)}
            />
            <Input
              label="Confirm new password"
              type="password"
              required
              minLength={12}
              maxLength={72}
              autoComplete="new-password"
              value={confirmPassword}
              onChange={(event) => setConfirmPassword(event.target.value)}
            />
            {error && <Feedback type="error" message={error} />}
            {message && <Feedback type="success" message={message} />}
            <Button type="submit" className="w-full" isLoading={isLoading} loadingText="Updating password...">
              Update password
            </Button>
            <Button
              type="button"
              variant="secondary"
              className="w-full"
              onClick={() => {
                setError('')
                setMessage('')
                setStep(2)
              }}
            >
              Back to verification
            </Button>
          </form>
        )}

        <p className="mt-5 text-center text-sm text-muted">
          <a href={role === 'CLIENT' ? '#/portal/login' : '#/admin/login'} className="font-medium text-link hover:underline">Back to sign in</a>
        </p>
      </section>
    </main>
  )
}
