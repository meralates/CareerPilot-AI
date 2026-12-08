import { useEffect, useState } from 'react'
import { resumeApi } from '@/api/resume'
import { contactApi } from '@/api/network'
import type { Application, ApplicationInput, ApplicationSource, ApplicationStatus, Contact, Resume } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { ApiError } from '@/lib/apiClient'

const SOURCES: ApplicationSource[] = ['LINKEDIN', 'CAREER_SITE', 'NETWORK', 'DIRECT_CV', 'OTHER']
const STATUSES: ApplicationStatus[] = ['SAVED', 'APPLIED', 'ASSESSMENT', 'INTERVIEW', 'OFFER', 'REJECTED', 'WITHDRAWN']

interface ApplicationFormDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  jobPostingId: number
  /** Verildiğinde dialog düzenleme modunda açılır (durum hariç tüm alanlar önceden doldurulur). */
  application?: Application | null
  onSubmit: (input: ApplicationInput) => Promise<void>
}

export function ApplicationFormDialog({ open, onOpenChange, jobPostingId, application, onSubmit }: ApplicationFormDialogProps) {
  const isEditing = application != null
  const [resumes, setResumes] = useState<Resume[]>([])
  const [contacts, setContacts] = useState<Contact[]>([])
  const [source, setSource] = useState<ApplicationSource>('DIRECT_CV')
  const [initialStatus, setInitialStatus] = useState<ApplicationStatus>('SAVED')
  const [resumeId, setResumeId] = useState<string>('NONE')
  const [referralContactId, setReferralContactId] = useState<string>('NONE')
  const [appliedDate, setAppliedDate] = useState('')
  const [notes, setNotes] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [isSaving, setIsSaving] = useState(false)

  useEffect(() => {
    if (open) {
      resumeApi.list().then(setResumes).catch(() => setResumes([]))
      contactApi.search().then(setContacts).catch(() => setContacts([]))
      setSource(application?.source ?? 'DIRECT_CV')
      setInitialStatus('SAVED')
      setResumeId(application?.resumeId ? String(application.resumeId) : 'NONE')
      setReferralContactId(application?.referralContactId ? String(application.referralContactId) : 'NONE')
      setAppliedDate(application?.appliedDate ?? '')
      setNotes(application?.notes ?? '')
      setError(null)
    }
  }, [open, application])

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault()
    setError(null)
    setIsSaving(true)
    try {
      await onSubmit({
        jobPostingId,
        source,
        // Durum yalnızca oluşturma anında burada belirlenir; düzenlemede mevcut durum
        // değiştirilmeden gönderilir — gerçek durum değişiklikleri yalnızca status
        // geçmişine tarihli bir event ekleyen ayrı PATCH akışıyla yapılır.
        status: application?.status ?? initialStatus,
        resumeId: resumeId === 'NONE' ? null : Number(resumeId),
        referralContactId: referralContactId === 'NONE' ? null : Number(referralContactId),
        appliedDate: appliedDate || null,
        notes: notes || null,
      })
      onOpenChange(false)
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not save this application.')
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent>
        <DialogHeader>
          <DialogTitle>{isEditing ? 'Edit application' : 'Add application'}</DialogTitle>
        </DialogHeader>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div className={isEditing ? '' : 'grid grid-cols-2 gap-3'}>
            {!isEditing && (
              <div>
                <Label>Status</Label>
                <Select value={initialStatus} onValueChange={(value) => setInitialStatus(value as ApplicationStatus)}>
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {STATUSES.map((s) => (
                      <SelectItem key={s} value={s}>
                        {s}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            )}
            <div>
              <Label>Source</Label>
              <Select value={source} onValueChange={(value) => setSource(value as ApplicationSource)}>
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {SOURCES.map((s) => (
                    <SelectItem key={s} value={s}>
                      {s.replace('_', ' ')}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>
          {isEditing && (
            <p className="text-xs text-muted-foreground">
              Status is changed from the application list, not here — this keeps the status history accurate.
            </p>
          )}
          <div>
            <Label>Application CV used</Label>
            <Select value={resumeId} onValueChange={setResumeId}>
              <SelectTrigger>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="NONE">Not selected yet</SelectItem>
                {resumes.map((resume) => (
                  <SelectItem key={resume.id} value={String(resume.id)}>
                    {resume.type === 'MASTER' ? 'Master CV' : 'Application CV'} v{resume.version}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          <div>
            <Label>Referral contact</Label>
            <Select value={referralContactId} onValueChange={setReferralContactId}>
              <SelectTrigger>
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="NONE">No referral</SelectItem>
                {contacts.map((contact) => (
                  <SelectItem key={contact.id} value={String(contact.id)}>
                    {contact.fullName}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          <div>
            <Label htmlFor="appliedDate">Applied date</Label>
            <Input id="appliedDate" type="date" value={appliedDate} onChange={(e) => setAppliedDate(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="notes">Notes</Label>
            <Textarea id="notes" rows={3} value={notes} onChange={(e) => setNotes(e.target.value)} />
          </div>
          {error && <p className="text-sm text-destructive">{error}</p>}
          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={isSaving}>
              {isSaving ? 'Saving…' : 'Save'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
