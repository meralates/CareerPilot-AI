import { useEffect, useState } from 'react'
import { profileApi } from '@/api/profile'
import type { Profile, ProfileUpdateInput } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import { useToast } from '@/components/ui/toast'
import { ApiError } from '@/lib/apiClient'

function toForm(profile: Profile) {
  return {
    fullName: profile.fullName,
    targetPosition: profile.targetPosition ?? '',
    email: profile.email ?? '',
    phone: profile.phone ?? '',
    location: profile.location ?? '',
    linkedinUrl: profile.linkedinUrl ?? '',
    githubUrl: profile.githubUrl ?? '',
    websiteUrl: profile.websiteUrl ?? '',
    professionalSummary: profile.professionalSummary ?? '',
  }
}

export default function EditProfileDialog({
  profile,
  open,
  onOpenChange,
  onSaved,
}: {
  profile: Profile
  open: boolean
  onOpenChange: (open: boolean) => void
  onSaved: (profile: Profile) => void
}) {
  const { showSuccess } = useToast()
  const [form, setForm] = useState(() => toForm(profile))
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (open) {
      setForm(toForm(profile))
      setError('')
    }
  }, [open, profile])

  function field(name: keyof typeof form) {
    return { value: form[name], onChange: (e: { target: { value: string } }) => setForm({ ...form, [name]: e.target.value }) }
  }

  async function submit(event: React.FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    const orNull = (value: string) => (value.trim() === '' ? null : value.trim())
    const input: ProfileUpdateInput = {
      fullName: form.fullName.trim(),
      targetPosition: orNull(form.targetPosition),
      email: orNull(form.email),
      phone: orNull(form.phone),
      location: orNull(form.location),
      linkedinUrl: orNull(form.linkedinUrl),
      githubUrl: orNull(form.githubUrl),
      websiteUrl: orNull(form.websiteUrl),
      professionalSummary: orNull(form.professionalSummary),
    }
    try {
      onSaved(await profileApi.update(input))
      showSuccess('Profile updated.')
      onOpenChange(false)
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not update your profile.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[90vh] max-w-xl overflow-y-auto">
        <DialogHeader>
          <DialogTitle>Edit profile</DialogTitle>
        </DialogHeader>
        <form onSubmit={submit} className="space-y-4">
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            <div>
              <Label htmlFor="ep-name">Full name</Label>
              <Input id="ep-name" required {...field('fullName')} />
            </div>
            <div>
              <Label htmlFor="ep-title">Professional title</Label>
              <Input id="ep-title" placeholder="e.g. Backend Engineer" {...field('targetPosition')} />
            </div>
            <div>
              <Label htmlFor="ep-email">Email</Label>
              <Input id="ep-email" type="email" {...field('email')} />
            </div>
            <div>
              <Label htmlFor="ep-phone">Phone</Label>
              <Input id="ep-phone" {...field('phone')} />
            </div>
            <div className="sm:col-span-2">
              <Label htmlFor="ep-location">Location</Label>
              <Input id="ep-location" placeholder="City, Country" {...field('location')} />
            </div>
            <div>
              <Label htmlFor="ep-linkedin">LinkedIn URL</Label>
              <Input id="ep-linkedin" placeholder="https://…" {...field('linkedinUrl')} />
            </div>
            <div>
              <Label htmlFor="ep-github">GitHub URL</Label>
              <Input id="ep-github" placeholder="https://…" {...field('githubUrl')} />
            </div>
            <div className="sm:col-span-2">
              <Label htmlFor="ep-website">Website URL</Label>
              <Input id="ep-website" placeholder="https://…" {...field('websiteUrl')} />
            </div>
          </div>
          <div>
            <Label htmlFor="ep-summary">Professional summary</Label>
            <Textarea id="ep-summary" rows={5} {...field('professionalSummary')} />
            <p className="mt-1 text-xs text-muted-foreground">
              Leave empty to use the summary built automatically from your profile data.
            </p>
          </div>
          {error && (
            <p role="alert" className="text-sm text-destructive">
              {error}
            </p>
          )}
          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={busy}>
              {busy ? 'Saving…' : 'Save changes'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
