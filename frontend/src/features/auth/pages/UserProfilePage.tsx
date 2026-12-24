/**
 * User profile component/module.
 * Purpose: Displays and updates the authenticated user's profile and account settings.
 * Props/state: No dedicated props contract; state is local to this screen.
 * Backend API: /auth profile endpoints.
 */
import { useEffect, useState, type FormEvent } from 'react'
import { Button, Feedback, Input, SectionHeading } from '../../../components/ui'
import type { AuthUser } from '../../../context/auth-context'
import { useAuth } from '../../../context/useAuth'
import api from '../../../lib/axios'
import { FaceVerificationModal } from '../components/FaceVerificationModal'
import { errorMessage } from '../utils'

export function UserProfilePage() {
  const { user, updateUser } = useAuth()
  const [profile, setProfile] = useState({ fullName: user?.fullName ?? '', phone: user?.phone ?? '' })
  const [passwords, setPasswords] = useState({ currentPassword: '', newPassword: '' })
  const [faceOpen, setFaceOpen] = useState(false)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [isLoading, setIsLoading] = useState(false)

  useEffect(() => {
    api.get<AuthUser>('/auth/me')
      .then(({ data }) => {
        updateUser(data)
        setProfile({ fullName: data.fullName, phone: data.phone ?? '' })
      })
      .catch((requestError: unknown) => setError(errorMessage(requestError)))
  }, [updateUser])

  const saveProfile = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setMessage('')
    setIsLoading(true)
    try {
      const { data } = await api.put<AuthUser>('/auth/profile', profile)
      updateUser(data)
      setMessage('Your profile has been updated.')
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const changePassword = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    setError('')
    setMessage('')
    setIsLoading(true)
    try {
      const { data } = await api.post<{ message: string }>('/auth/change-password', passwords)
      setMessage(data.message)
      setPasswords({ currentPassword: '', newPassword: '' })
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const faceEnrolled = () => {
    if (user) updateUser({ ...user, faceEnrolled: true })
    setMessage('Face verification has been enrolled.')
  }

  return (
    <div className="space-y-6">
      <SectionHeading title="User profile" subtitle="Manage your personal information and sign-in security." />
      {error && <Feedback type="error" message={error} />}
      {message && <Feedback type="success" message={message} />}
      <div className="grid gap-6 lg:grid-cols-2">
        <form className="space-y-4 rounded-card border border-border bg-surface p-6" onSubmit={saveProfile}>
          <h2 className="text-base font-semibold text-text">Personal information</h2>
          <Input label="Full name" required value={profile.fullName} onChange={(event) => setProfile({ ...profile, fullName: event.target.value })} />
          <Input label="Email address" type="email" disabled value={user?.email ?? ''} />
          <Input label="Phone" type="tel" value={profile.phone} onChange={(event) => setProfile({ ...profile, phone: event.target.value })} />
          <Button type="submit" isLoading={isLoading}>Save profile</Button>
        </form>
        <div className="space-y-6">
          <form className="space-y-4 rounded-card border border-border bg-surface p-6" onSubmit={changePassword}>
            <h2 className="text-base font-semibold text-text">Change password</h2>
            <Input label="Current password" type="password" required autoComplete="current-password" value={passwords.currentPassword} onChange={(event) => setPasswords({ ...passwords, currentPassword: event.target.value })} />
            <Input label="New password" type="password" required minLength={12} autoComplete="new-password" helperText="Use at least 12 characters." value={passwords.newPassword} onChange={(event) => setPasswords({ ...passwords, newPassword: event.target.value })} />
            <Button type="submit" variant="secondary" isLoading={isLoading}>Update password</Button>
          </form>
          <section className="space-y-3 rounded-card border border-border bg-surface p-6">
            <h2 className="text-base font-semibold text-text">Face verification</h2>
            <p className="text-sm text-muted">
              {user?.faceEnrolled ? 'A face template is enrolled for high-risk sign-ins.' : 'Enroll a face template to complete high-risk sign-ins.'}
            </p>
            <Button variant="secondary" onClick={() => setFaceOpen(true)}>
              {user?.faceEnrolled ? 'Re-enroll face' : 'Enroll face'}
            </Button>
          </section>
        </div>
      </div>
      <FaceVerificationModal open={faceOpen} mode="enroll" onOpenChange={setFaceOpen} onComplete={faceEnrolled} />
    </div>
  )
}
