import { useEffect, useState } from 'react'
import { profileApi } from '@/api/profile'
import type { Profile } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { LoadingState } from '@/components/ui/spinner'
import { useToast } from '@/components/ui/toast'
import { ApiError } from '@/lib/apiClient'

export default function OverviewTab() {
  const { showSuccess, showError } = useToast()
  const [profile, setProfile] = useState<Profile | null>(null)
  const [fullName, setFullName] = useState('')
  const [targetPosition, setTargetPosition] = useState('')
  const [isLoading, setIsLoading] = useState(true)
  const [isSaving, setIsSaving] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)

  useEffect(() => {
    profileApi
      .get()
      .then((data) => {
        setProfile(data)
        setFullName(data.fullName)
        setTargetPosition(data.targetPosition ?? '')
      })
      .finally(() => setIsLoading(false))
  }, [])

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault()
    setFormError(null)
    setIsSaving(true)
    try {
      const updated = await profileApi.update({ fullName, targetPosition: targetPosition || null })
      setProfile(updated)
      showSuccess('Profile updated.')
    } catch (err) {
      const message = err instanceof ApiError ? err.message : 'Could not update your profile.'
      setFormError(message)
      showError(message)
    } finally {
      setIsSaving(false)
    }
  }

  if (isLoading) return <LoadingState label="Loading profile…" />

  return (
    <form onSubmit={handleSubmit} className="max-w-md space-y-4">
      <div>
        <Label htmlFor="fullName">Full name</Label>
        <Input id="fullName" required value={fullName} onChange={(e) => setFullName(e.target.value)} />
      </div>
      <div>
        <Label htmlFor="targetPosition">Target position</Label>
        <Input
          id="targetPosition"
          placeholder="e.g. Backend Engineer"
          value={targetPosition}
          onChange={(e) => setTargetPosition(e.target.value)}
        />
      </div>
      {formError && <p className="text-sm text-destructive">{formError}</p>}
      <Button type="submit" disabled={isSaving}>
        {isSaving ? 'Saving…' : 'Save changes'}
      </Button>
      {profile && (
        <p className="text-xs text-muted-foreground">
          Last updated {new Date(profile.updatedAt).toLocaleString()}
        </p>
      )}
    </form>
  )
}
