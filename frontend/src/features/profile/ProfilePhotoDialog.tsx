import { useEffect, useState, type ChangeEvent } from 'react'
import { profileApi } from '@/api/profile'
import type { Profile } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { useToast } from '@/components/ui/toast'
import { ApiError } from '@/lib/apiClient'
import ProfileAvatar from './ProfileAvatar'

export const MAX_PHOTO_BYTES = 2 * 1024 * 1024
const ALLOWED = ['image/jpeg', 'image/png']

export default function ProfilePhotoDialog({
  profile,
  open,
  onOpenChange,
  onChanged,
}: {
  profile: Profile
  open: boolean
  onOpenChange: (open: boolean) => void
  onChanged: (profile: Profile) => void
}) {
  const { showSuccess } = useToast()
  const [file, setFile] = useState<File | null>(null)
  const [preview, setPreview] = useState<string | null>(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (!open) {
      setFile(null)
      setError('')
    }
  }, [open])

  useEffect(() => {
    if (!file) {
      setPreview(null)
      return
    }
    const url = URL.createObjectURL(file)
    setPreview(url)
    return () => URL.revokeObjectURL(url)
  }, [file])

  function choose(event: ChangeEvent<HTMLInputElement>) {
    const selected = event.target.files?.[0] ?? null
    setError('')
    if (!selected) return
    if (!ALLOWED.includes(selected.type)) {
      setFile(null)
      setError('Only JPEG and PNG photos are supported.')
      return
    }
    if (selected.size > MAX_PHOTO_BYTES) {
      setFile(null)
      setError('The photo must be 2 MB or smaller.')
      return
    }
    setFile(selected)
  }

  async function run(action: () => Promise<Profile>, success: string) {
    setBusy(true)
    setError('')
    try {
      onChanged(await action())
      showSuccess(success)
      onOpenChange(false)
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not update the photo.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle>{profile.hasPhoto ? 'Change profile photo' : 'Upload profile photo'}</DialogTitle>
          <DialogDescription>JPEG or PNG, up to 2 MB.</DialogDescription>
        </DialogHeader>
        <div className="flex flex-col items-center gap-4">
          {preview ? (
            <img src={preview} alt="Selected photo preview" className="h-32 w-32 rounded-full object-cover" />
          ) : (
            <ProfileAvatar name={profile.fullName} hasPhoto={profile.hasPhoto} version={profile.updatedAt} className="h-32 w-32 text-3xl" />
          )}
          <div className="w-full">
            <Label htmlFor="photoFile">Choose a photo</Label>
            <Input id="photoFile" type="file" accept="image/jpeg,image/png" onChange={choose} />
          </div>
          {error && (
            <p role="alert" className="text-sm text-destructive">
              {error}
            </p>
          )}
        </div>
        <DialogFooter>
          {profile.hasPhoto && (
            <Button type="button" variant="outline" disabled={busy} onClick={() => run(profileApi.removePhoto, 'Photo removed.')}>
              Remove photo
            </Button>
          )}
          <Button type="button" disabled={!file || busy} onClick={() => file && run(() => profileApi.uploadPhoto(file), 'Photo saved.')}>
            {busy ? 'Saving…' : 'Save photo'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
