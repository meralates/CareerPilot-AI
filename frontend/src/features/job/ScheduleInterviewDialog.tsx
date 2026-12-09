import { useEffect, useState } from 'react'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { ApiError } from '@/lib/apiClient'
import { instantToIstanbulInput, istanbulInputToInstant } from '@/lib/istanbul'

interface ScheduleInterviewDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  /** Mevcut planlanan zaman (ISO instant) veya null. */
  scheduledAt: string | null
  onSubmit: (scheduledAt: string | null) => Promise<void>
}

export function ScheduleInterviewDialog({ open, onOpenChange, scheduledAt, onSubmit }: ScheduleInterviewDialogProps) {
  const [value, setValue] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [isSaving, setIsSaving] = useState(false)

  useEffect(() => {
    if (open) {
      setValue(scheduledAt ? instantToIstanbulInput(scheduledAt) : '')
      setError(null)
    }
  }, [open, scheduledAt])

  async function save(next: string | null) {
    setIsSaving(true)
    setError(null)
    try {
      await onSubmit(next)
      onOpenChange(false)
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not save the interview date.')
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-sm">
        <DialogHeader>
          <DialogTitle>Interview date and time</DialogTitle>
        </DialogHeader>
        <div>
          <Label htmlFor="interview-at">Istanbul time</Label>
          <Input id="interview-at" type="datetime-local" value={value} onChange={(e) => setValue(e.target.value)} />
        </div>
        {error && <p className="text-sm text-destructive">{error}</p>}
        <DialogFooter>
          {scheduledAt && (
            <Button type="button" variant="outline" disabled={isSaving} onClick={() => save(null)}>
              Clear date
            </Button>
          )}
          <Button type="button" disabled={isSaving || !value} onClick={() => save(istanbulInputToInstant(value))}>
            Save
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
