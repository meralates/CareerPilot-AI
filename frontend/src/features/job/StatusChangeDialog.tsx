import { useEffect, useState } from 'react'
import type { ApplicationStatus, ResponseSource } from '@/api/types'
import type { StatusChangeOptions } from '@/api/application'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { ApiError } from '@/lib/apiClient'
import { istanbulInputToInstant } from '@/lib/istanbul'

export const RESPONSE_SOURCE_LABELS: Record<ResponseSource, string> = {
  USER_UPDATE: 'My own update',
  COMPANY_RESPONSE: 'Response from the company',
  AUTO_ACKNOWLEDGEMENT: 'Automatic "application received" message',
}

interface StatusChangeDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  status: ApplicationStatus | null
  onSubmit: (options: StatusChangeOptions) => Promise<void>
}

/**
 * Durum değişikliğinde "kim güncelledi" bilgisini toplar: yalnızca şirketten gelen gerçek geri dönüşler
 * Application Insights'ta Response Rate'e girer. INTERVIEW için planlanan zaman (Europe/Istanbul) alınır.
 */
export function StatusChangeDialog({ open, onOpenChange, status, onSubmit }: StatusChangeDialogProps) {
  const [source, setSource] = useState<ResponseSource>('USER_UPDATE')
  const [scheduledAt, setScheduledAt] = useState('')
  const [notes, setNotes] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [isSaving, setIsSaving] = useState(false)

  useEffect(() => {
    if (open) {
      setSource('USER_UPDATE')
      setScheduledAt('')
      setNotes('')
      setError(null)
    }
  }, [open])

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault()
    setIsSaving(true)
    setError(null)
    try {
      await onSubmit({
        notes: notes || undefined,
        responseSource: source,
        scheduledAt: status === 'INTERVIEW' && scheduledAt ? istanbulInputToInstant(scheduledAt) : undefined,
      })
      onOpenChange(false)
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not change the status.')
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-md">
        <DialogHeader>
          <DialogTitle>Change status to {status}</DialogTitle>
          <DialogDescription>
            Only responses from the company count towards your response rate in Application Insights.
          </DialogDescription>
        </DialogHeader>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <Label htmlFor="status-source">Who is this update from?</Label>
            <Select value={source} onValueChange={(value) => setSource(value as ResponseSource)}>
              <SelectTrigger id="status-source">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {(Object.keys(RESPONSE_SOURCE_LABELS) as ResponseSource[]).map((value) => (
                  <SelectItem key={value} value={value}>
                    {RESPONSE_SOURCE_LABELS[value]}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>
          {status === 'INTERVIEW' && (
            <div>
              <Label htmlFor="status-scheduled">Interview date and time (Istanbul time, optional)</Label>
              <Input
                id="status-scheduled"
                type="datetime-local"
                value={scheduledAt}
                onChange={(e) => setScheduledAt(e.target.value)}
              />
              <p className="mt-1 text-xs text-muted-foreground">Shown in your Career Calendar and Dashboard.</p>
            </div>
          )}
          <div>
            <Label htmlFor="status-notes">Notes</Label>
            <Textarea id="status-notes" rows={2} value={notes} onChange={(e) => setNotes(e.target.value)} />
          </div>
          {error && <p className="text-sm text-destructive">{error}</p>}
          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
              Cancel
            </Button>
            <Button type="submit" disabled={isSaving}>
              {isSaving ? 'Saving…' : 'Change status'}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  )
}
