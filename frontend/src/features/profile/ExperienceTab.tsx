import { Briefcase, Pencil, Plus, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { workExperienceApi } from '@/api/workExperience'
import type { EmploymentType, WorkExperience, WorkExperienceInput } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { ConfirmDialog } from '@/components/ui/confirm-dialog'
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { EmptyState } from '@/components/ui/empty-state'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { LoadingState } from '@/components/ui/spinner'
import { Textarea } from '@/components/ui/textarea'
import { useToast } from '@/components/ui/toast'
import { ApiError } from '@/lib/apiClient'
import { useAsyncList } from '@/lib/useAsyncList'

const EMPLOYMENT_TYPES: EmploymentType[] = ['FULL_TIME', 'PART_TIME', 'INTERNSHIP', 'FREELANCE', 'CONTRACT']

const EMPTY_FORM: WorkExperienceInput = {
  company: '',
  title: '',
  employmentType: 'FULL_TIME',
  startDate: '',
  endDate: '',
  current: false,
  description: '',
}

export default function ExperienceTab() {
  const { items, isLoading, error, reload } = useAsyncList(() => workExperienceApi.list())
  const { showSuccess, showError } = useToast()
  const [dialogOpen, setDialogOpen] = useState(false)
  const [editing, setEditing] = useState<WorkExperience | null>(null)
  const [form, setForm] = useState<WorkExperienceInput>(EMPTY_FORM)
  const [formError, setFormError] = useState<string | null>(null)
  const [isSaving, setIsSaving] = useState(false)
  const [deleteTarget, setDeleteTarget] = useState<WorkExperience | null>(null)

  function openCreate() {
    setEditing(null)
    setForm(EMPTY_FORM)
    setFormError(null)
    setDialogOpen(true)
  }

  function openEdit(item: WorkExperience) {
    setEditing(item)
    setForm({
      company: item.company,
      title: item.title,
      employmentType: item.employmentType,
      startDate: item.startDate ?? '',
      endDate: item.endDate ?? '',
      current: item.current,
      description: item.description ?? '',
    })
    setFormError(null)
    setDialogOpen(true)
  }

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault()
    setFormError(null)
    setIsSaving(true)
    try {
      const payload: WorkExperienceInput = {
        ...form,
        startDate: form.startDate || null,
        endDate: form.current ? null : form.endDate || null,
        description: form.description || null,
      }
      if (editing) {
        await workExperienceApi.update(editing.id, payload)
        showSuccess('Work experience updated.')
      } else {
        await workExperienceApi.create(payload)
        showSuccess('Work experience added.')
      }
      setDialogOpen(false)
      reload()
    } catch (err) {
      setFormError(err instanceof ApiError ? err.message : 'Could not save this entry.')
    } finally {
      setIsSaving(false)
    }
  }

  async function handleDelete() {
    if (!deleteTarget) return
    try {
      await workExperienceApi.remove(deleteTarget.id)
      showSuccess('Work experience deleted.')
      reload()
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not delete this entry.')
    }
  }

  if (isLoading) return <LoadingState label="Loading experience…" />

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <h2 className="text-lg font-semibold text-foreground">Work Experience</h2>
        <Button size="sm" onClick={openCreate}>
          <Plus className="h-4 w-4" />
          Add experience
        </Button>
      </div>

      {error && <p className="text-sm text-destructive">{error}</p>}

      {items.length === 0 && !error ? (
        <EmptyState icon={Briefcase} title="No work experience added yet" description="Add jobs and internships." />
      ) : (
        <div className="space-y-3">
          {items.map((item) => (
            <div key={item.id} className="rounded-lg border border-border bg-card p-4">
              <div className="flex items-start justify-between gap-4">
                <div>
                  <div className="flex items-center gap-2">
                    <p className="font-medium text-foreground">
                      {item.title} · {item.company}
                    </p>
                    {item.current && <Badge variant="success">Current</Badge>}
                  </div>
                  <p className="text-sm text-muted-foreground">{item.employmentType.replace('_', ' ')}</p>
                  <p className="text-xs text-muted-foreground">
                    {[item.startDate, item.current ? 'Present' : item.endDate].filter(Boolean).join(' – ')}
                  </p>
                  {item.description && <p className="mt-2 text-sm text-foreground">{item.description}</p>}
                </div>
                <div className="flex shrink-0 gap-1">
                  <Button variant="ghost" size="sm" onClick={() => openEdit(item)} aria-label="Edit">
                    <Pencil className="h-4 w-4" />
                  </Button>
                  <Button variant="ghost" size="sm" onClick={() => setDeleteTarget(item)} aria-label="Delete">
                    <Trash2 className="h-4 w-4 text-destructive" />
                  </Button>
                </div>
              </div>
            </div>
          ))}
        </div>
      )}

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{editing ? 'Edit experience' : 'Add experience'}</DialogTitle>
          </DialogHeader>
          <form onSubmit={handleSubmit} className="space-y-4">
            <div className="grid grid-cols-2 gap-3">
              <div>
                <Label htmlFor="company">Company</Label>
                <Input id="company" required value={form.company} onChange={(e) => setForm({ ...form, company: e.target.value })} />
              </div>
              <div>
                <Label htmlFor="title">Title</Label>
                <Input id="title" required value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
              </div>
            </div>
            <div>
              <Label>Employment type</Label>
              <Select
                value={form.employmentType}
                onValueChange={(value) => setForm({ ...form, employmentType: value as EmploymentType })}
              >
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {EMPLOYMENT_TYPES.map((type) => (
                    <SelectItem key={type} value={type}>
                      {type.replace('_', ' ')}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <Label htmlFor="startDate">Start date</Label>
                <Input
                  id="startDate"
                  type="date"
                  value={form.startDate ?? ''}
                  onChange={(e) => setForm({ ...form, startDate: e.target.value })}
                />
              </div>
              <div>
                <Label htmlFor="endDate">End date</Label>
                <Input
                  id="endDate"
                  type="date"
                  disabled={form.current}
                  value={form.endDate ?? ''}
                  onChange={(e) => setForm({ ...form, endDate: e.target.value })}
                />
              </div>
            </div>
            <label className="flex items-center gap-2 text-sm text-foreground">
              <input
                type="checkbox"
                checked={form.current}
                onChange={(e) => setForm({ ...form, current: e.target.checked })}
                className="h-4 w-4 rounded border-input accent-primary"
              />
              I currently work here
            </label>
            <div>
              <Label htmlFor="description">Description</Label>
              <Textarea
                id="description"
                rows={3}
                value={form.description ?? ''}
                onChange={(e) => setForm({ ...form, description: e.target.value })}
              />
            </div>
            {formError && <p className="text-sm text-destructive">{formError}</p>}
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setDialogOpen(false)}>
                Cancel
              </Button>
              <Button type="submit" disabled={isSaving}>
                {isSaving ? 'Saving…' : 'Save'}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <ConfirmDialog
        open={deleteTarget !== null}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
        title="Delete work experience?"
        description={`This will permanently remove "${deleteTarget?.title}" at "${deleteTarget?.company}". This cannot be undone.`}
        onConfirm={handleDelete}
      />
    </div>
  )
}
