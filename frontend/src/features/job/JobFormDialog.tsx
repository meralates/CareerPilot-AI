import { useEffect, useState } from 'react'
import type { JobPosting, JobPostingInput, WorkMode } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Textarea } from '@/components/ui/textarea'
import { ApiError } from '@/lib/apiClient'

const WORK_MODES: WorkMode[] = ['REMOTE', 'HYBRID', 'ON_SITE']

const EMPTY_FORM: JobPostingInput = {
  company: '',
  position: '',
  seniority: '',
  location: '',
  workMode: undefined,
  url: '',
  fullText: '',
  salary: undefined,
  deadline: '',
}

interface JobFormDialogProps {
  open: boolean
  onOpenChange: (open: boolean) => void
  job?: JobPosting | null
  onSubmit: (input: JobPostingInput) => Promise<void>
}

export function JobFormDialog({ open, onOpenChange, job, onSubmit }: JobFormDialogProps) {
  const [form, setForm] = useState<JobPostingInput>(EMPTY_FORM)
  const [error, setError] = useState<string | null>(null)
  const [isSaving, setIsSaving] = useState(false)

  useEffect(() => {
    if (open) {
      setError(null)
      setForm(
        job
          ? {
              company: job.company,
              position: job.position,
              seniority: job.seniority ?? '',
              location: job.location ?? '',
              workMode: job.workMode ?? undefined,
              url: job.url ?? '',
              fullText: job.fullText,
              salary: job.salary ?? undefined,
              deadline: job.deadline ?? '',
            }
          : EMPTY_FORM,
      )
    }
  }, [open, job])

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault()
    setError(null)
    setIsSaving(true)
    try {
      await onSubmit({
        ...form,
        seniority: form.seniority || null,
        location: form.location || null,
        workMode: form.workMode || null,
        url: form.url || null,
        salary: form.salary || null,
        deadline: form.deadline || null,
      })
      onOpenChange(false)
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not save this job posting.')
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-xl">
        <DialogHeader>
          <DialogTitle>{job ? 'Edit job posting' : 'Add job posting'}</DialogTitle>
        </DialogHeader>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="grid grid-cols-2 gap-3">
            <div>
              <Label htmlFor="company">Company</Label>
              <Input id="company" required value={form.company} onChange={(e) => setForm({ ...form, company: e.target.value })} />
            </div>
            <div>
              <Label htmlFor="position">Position</Label>
              <Input id="position" required value={form.position} onChange={(e) => setForm({ ...form, position: e.target.value })} />
            </div>
          </div>
          <div className="grid grid-cols-3 gap-3">
            <div>
              <Label htmlFor="seniority">Seniority</Label>
              <Input
                id="seniority"
                placeholder="Mid, Senior…"
                value={form.seniority ?? ''}
                onChange={(e) => setForm({ ...form, seniority: e.target.value })}
              />
            </div>
            <div>
              <Label htmlFor="location">Location</Label>
              <Input id="location" value={form.location ?? ''} onChange={(e) => setForm({ ...form, location: e.target.value })} />
            </div>
            <div>
              <Label>Work mode</Label>
              <Select
                value={form.workMode ?? 'UNSET'}
                onValueChange={(value) => setForm({ ...form, workMode: value === 'UNSET' ? undefined : (value as WorkMode) })}
              >
                <SelectTrigger>
                  <SelectValue placeholder="Select" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="UNSET">Not specified</SelectItem>
                  {WORK_MODES.map((mode) => (
                    <SelectItem key={mode} value={mode}>
                      {mode.replace('_', '-')}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>
          <div className="grid grid-cols-3 gap-3">
            <div className="col-span-2">
              <Label htmlFor="url">Posting URL</Label>
              <Input id="url" type="url" value={form.url ?? ''} onChange={(e) => setForm({ ...form, url: e.target.value })} />
            </div>
            <div>
              <Label htmlFor="deadline">Deadline</Label>
              <Input
                id="deadline"
                type="date"
                value={form.deadline ?? ''}
                onChange={(e) => setForm({ ...form, deadline: e.target.value })}
              />
            </div>
          </div>
          <div>
            <Label htmlFor="salary">Salary (optional)</Label>
            <Input
              id="salary"
              type="number"
              value={form.salary ?? ''}
              onChange={(e) => setForm({ ...form, salary: e.target.value ? Number(e.target.value) : undefined })}
            />
          </div>
          <div>
            <Label htmlFor="fullText">Full job description</Label>
            <Textarea
              id="fullText"
              required
              rows={6}
              value={form.fullText}
              onChange={(e) => setForm({ ...form, fullText: e.target.value })}
            />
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
