import { useEffect, useState } from 'react'
import { jobApi } from '@/api/job'
import { contactApi } from '@/api/network'
import type { CalendarEventDetail, CalendarEventInput, CalendarEventType, Contact, JobPosting } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { ApiError } from '@/lib/apiClient'
import { EVENT_TYPES, EVENT_TYPE_META } from './eventTypes'

const NONE = 'none'

interface EventFormDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  /** Düzenlenen manuel etkinlik; yoksa yeni etkinlik. */
  event?: CalendarEventDetail | null
  defaultDate: string
  onSubmit: (input: CalendarEventInput) => Promise<void>
}

export function EventFormDialog({ open, onOpenChange, event, defaultDate, onSubmit }: EventFormDialogProps) {
  const [title, setTitle] = useState('')
  const [eventType, setEventType] = useState<CalendarEventType>('PERSONAL')
  const [date, setDate] = useState(defaultDate)
  const [time, setTime] = useState('')
  const [description, setDescription] = useState('')
  const [jobId, setJobId] = useState(NONE)
  const [contactId, setContactId] = useState(NONE)
  const [jobs, setJobs] = useState<JobPosting[]>([])
  const [contacts, setContacts] = useState<Contact[]>([])
  const [error, setError] = useState<string | null>(null)
  const [isSaving, setIsSaving] = useState(false)

  useEffect(() => {
    if (!open) return
    setError(null)
    setTitle(event?.title ?? '')
    setEventType(event?.eventType ?? 'PERSONAL')
    setDate(event?.date ?? defaultDate)
    setTime(event?.time ? event.time.slice(0, 5) : '')
    setDescription(event?.description ?? '')
    setJobId(event?.jobPostingId ? String(event.jobPostingId) : NONE)
    setContactId(event?.contactId ? String(event.contactId) : NONE)
    jobApi.search({ size: 100 }).then((page) => setJobs(page.items)).catch(() => setJobs([]))
    contactApi.search().then(setContacts).catch(() => setContacts([]))
  }, [open, event, defaultDate])

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setIsSaving(true)
    setError(null)
    try {
      await onSubmit({
        title: title.trim(),
        eventType,
        date,
        time: time || null,
        description: description || null,
        jobPostingId: jobId === NONE ? null : Number(jobId),
        contactId: contactId === NONE ? null : Number(contactId),
      })
      onOpenChange(false)
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not save this event.')
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-lg">
        <DialogHeader>
          <DialogTitle>{event ? 'Edit event' : 'Add event'}</DialogTitle>
        </DialogHeader>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <Label htmlFor="event-title">Title</Label>
            <Input id="event-title" required maxLength={200} value={title} onChange={(e) => setTitle(e.target.value)} />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label htmlFor="event-type">Event type</Label>
              <Select value={eventType} onValueChange={(v) => setEventType(v as CalendarEventType)}>
                <SelectTrigger id="event-type">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {EVENT_TYPES.map((type) => (
                    <SelectItem key={type} value={type}>
                      {EVENT_TYPE_META[type].label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div>
              <Label htmlFor="event-date">Date</Label>
              <Input id="event-date" type="date" required value={date} onChange={(e) => setDate(e.target.value)} />
            </div>
          </div>
          <div>
            <Label htmlFor="event-time">Time (optional, Istanbul time)</Label>
            <Input id="event-time" type="time" value={time} onChange={(e) => setTime(e.target.value)} />
          </div>
          <div>
            <Label htmlFor="event-description">Description</Label>
            <Textarea id="event-description" rows={3} value={description} onChange={(e) => setDescription(e.target.value)} />
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label htmlFor="event-job">Related job (optional)</Label>
              <Select value={jobId} onValueChange={setJobId}>
                <SelectTrigger id="event-job">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value={NONE}>None</SelectItem>
                  {jobs.map((job) => (
                    <SelectItem key={job.id} value={String(job.id)}>
                      {job.company} — {job.position}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div>
              <Label htmlFor="event-contact">Related contact (optional)</Label>
              <Select value={contactId} onValueChange={setContactId}>
                <SelectTrigger id="event-contact">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value={NONE}>None</SelectItem>
                  {contacts.map((contact) => (
                    <SelectItem key={contact.id} value={String(contact.id)}>
                      {contact.fullName}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>
          {error && <p className="text-sm text-destructive">{error}</p>}
          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={isSaving || !title.trim()}>
              {isSaving ? 'Saving…' : 'Save event'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
