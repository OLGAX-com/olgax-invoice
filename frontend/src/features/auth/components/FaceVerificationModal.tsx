/**
 * Face verification modal component/module.
 * Purpose: Coordinates webcam capture, fallback behavior, and face verification with the authentication backend.
 * Props/state: Component props are declared alongside the component; authentication and branch state are integrated through hooks/context.
 * Backend API: /auth face verification.
 */
import { useEffect, useRef, useState } from 'react'
import { Button, Callout, Dialog, Feedback } from '../../../components/ui'
import type { AuthResponse } from '../../../context/auth-context'
import api from '../../../lib/axios'
import { encodeEmbedding, errorMessage, simulatedEmbedding } from '../utils'

interface FaceVerificationModalProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  challengeToken?: string
  mode?: 'verify' | 'enroll'
  onComplete: (response?: AuthResponse) => void
}

export function FaceVerificationModal({
  open,
  onOpenChange,
  challengeToken,
  mode = 'verify',
  onComplete,
}: FaceVerificationModalProps) {
  const videoRef = useRef<HTMLVideoElement>(null)
  const streamRef = useRef<MediaStream | null>(null)
  // Capture state is kept separate from modal UI state so webcam/capture failures can use a safe fallback.
  const [cameraUnavailable, setCameraUnavailable] = useState(() => !navigator.mediaDevices?.getUserMedia)
  const [isLoading, setIsLoading] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    if (!open) return
    let active = true
    if (!navigator.mediaDevices?.getUserMedia) return
    navigator.mediaDevices.getUserMedia({ video: { facingMode: 'user' }, audio: false })
      .then((cameraStream) => {
        if (!active) {
          cameraStream.getTracks().forEach((track) => track.stop())
          return
        }
        streamRef.current = cameraStream
        if (videoRef.current) videoRef.current.srcObject = cameraStream
        setCameraUnavailable(false)
      })
      .catch(() => {
        if (active) setCameraUnavailable(true)
      })
    return () => {
      active = false
      streamRef.current?.getTracks().forEach((track) => track.stop())
      streamRef.current = null
    }
  }, [open])

  const submitEmbedding = async (embedding: number[]) => {
    setError('')
    setIsLoading(true)
    try {
      const payload = {
        challengeToken: mode === 'verify' ? challengeToken : undefined,
        embeddingBase64: encodeEmbedding(embedding),
      }
      if (mode === 'enroll') {
        await api.post('/auth/enroll-face', payload)
        onComplete()
      } else {
        const response = await api.post<AuthResponse>('/auth/verify-face', payload)
        onComplete(response.data)
      }
      onOpenChange(false)
    } catch (requestError) {
      setError(errorMessage(requestError))
    } finally {
      setIsLoading(false)
    }
  }

  const capture = () => {
    const video = videoRef.current
    if (!video || video.readyState < HTMLMediaElement.HAVE_CURRENT_DATA) {
      setError('The camera is not ready yet. Try again in a moment.')
      return
    }
    const canvas = document.createElement('canvas')
    canvas.width = 8
    canvas.height = 8
    const context = canvas.getContext('2d', { willReadFrequently: true })
    if (!context) {
      setError('This browser could not capture a camera frame.')
      return
    }
    context.drawImage(video, 0, 0, canvas.width, canvas.height)
    const pixels = context.getImageData(0, 0, canvas.width, canvas.height).data
    const values = Array.from({ length: 64 }, (_, index) => {
      const pixel = index * 4
      return (pixels[pixel] * 0.299 + pixels[pixel + 1] * 0.587 + pixels[pixel + 2] * 0.114) / 255
    })
    void submitEmbedding(values)
  }

  const simulateCapture = () => void submitEmbedding(simulatedEmbedding())

  return (
    <Dialog
      open={open}
      onOpenChange={onOpenChange}
      title={mode === 'enroll' ? 'Enroll face verification' : 'Verify your identity'}
      description={mode === 'enroll'
        ? 'Center your face in the camera frame to enroll this device.'
        : 'A high-risk sign-in was detected. Verify your identity to continue.'}
    >
      <div className="space-y-4">
        <video
          ref={videoRef}
          autoPlay
          muted
          playsInline
          className="w-full aspect-video rounded-input bg-sidebar object-cover"
        />
        {cameraUnavailable && (
          <Callout variant="warning" title="Camera unavailable">
            Camera simulation is available for local development only. It is not a production identity check.
          </Callout>
        )}
        {error && <Feedback type="error" message={error} />}
        <div className="flex flex-wrap justify-end gap-3">
          {cameraUnavailable && import.meta.env.DEV && (
            <Button variant="secondary" disabled={isLoading} onClick={simulateCapture}>
              Simulate capture (development)
            </Button>
          )}
          {!cameraUnavailable && (
            <Button isLoading={isLoading} onClick={capture}>
              Capture and continue
            </Button>
          )}
        </div>
      </div>
    </Dialog>
  )
}
