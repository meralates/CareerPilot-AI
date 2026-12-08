import { GraduationCap, Pencil, Plus, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { educationApi } from '@/api/education'
import type { Education, EducationInput } from '@/api/types'
import { Button } from '@/components/ui/button'
import { ConfirmDialog } from '@/components/ui/confirm-dialog'
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { EmptyState } from '@/components/ui/empty-state'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { LoadingState } from '@/components/ui/spinner'
import { Textarea } from '@/components/ui/textarea'
import { useToast } from '@/components/ui/toast'
import { ApiError } from '@/lib/apiClient'
import { useAsyncList } from '@/lib/useAsyncList'

const EMPTY_FORM: EducationInput = {
  institution: '',
  degree: '',
  fieldOfStudy: '',
  startDate: '',
  endDate: '',
  description: '',
}

export default function EducationTab() {
  const { items, isLoading, error, reload } = useAsyncList(() => educationApi.list())
  const { showSuccess, showError } = useToast()
  const [dialogOpen, setDialogOpen] = useState(false)
  const [editing, setEditing] = useState<Education | null>(null)
  const [form, setForm] = useState<EducationInput>(EMPTY_FORM)
  const [formError, setFormError] = useState<string | null>(null)
  const [isSaving, setIsSaving] = useState(false)
  const [deleteTarget, setDeleteTarget] = useState<Education | null>(null)

  function openCreate() {
    setEditing(null)
    setForm(EMPTY_FORM)
    setFormError(null)
    setDialogOpen(true)
  }

  function openEdit(item: Education) {
    setEditing(item)
    setForm({
      institution: item.institution,
      degree: item.degree ?? '',
      fieldOfStudy: item.fieldOfStudy ?? '',
      startDate: item.startDate ?? '',
      endDate: item.endDate ?? '',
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
      const payload: EducationInput = {
        ...form,
        degree: form.degree || null,
        fieldOfStudy: form.fieldOfStudy || null,
        startDate: form.startDate || null,
        endDate: form.endDate || null,
        description: form.description || null,
      }
      if (editing) {
        await educationApi.update(editing.id, payload)
        showSuccess('Education entry updated.')
      } else {
        await educationApi.create(payload)
        showSuccess('Education entry added.')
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
      await educationApi.remove(deleteTarget.id)
      showSuccess('Education entry deleted.')
      reload()
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not delete this entry.')
    }
  }

  if (isLoading) return <LoadingState label="Loading education…" />

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <h2 className="text-lg font-semibold text-foreground">Education</h2>
        <Button size="sm" onClick={openCreate}>
          <Plus className="h-4 w-4" />
          Add education
        </Button>
      </div>

      {error && <p className="text-sm text-destructive">{error}</p>}

      {items.length === 0 && !error ? (
        <EmptyState icon={GraduationCap} title="No education added yet" description="Add your degrees and schools." />
      ) : (
        <div className="space-y-3">
          {items.map((item) => (
            <div key={item.id} className="rounded-lg border border-border bg-card p-4">
              <div className="flex items-start justify-between gap-4">
                <div>
                  <p className="font-medium text-foreground">{item.institution}</p>
                  <p className="text-sm text-muted-foreground">
                    {[item.degree, item.fieldOfStudy].filter(Boolean).join(' · ')}
                  </p>
                  <p className="text-xs text-muted-foreground">
                    {[item.startDate, item.endDate].filter(Boolean).join(' – ')}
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
            <DialogTitle>{editing ? 'Edit education' : 'Add education'}</DialogTitle>
          </DialogHeader>
          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <Label htmlFor="institution">Institution</Label>
              <Input
                id="institution"
                required
                value={form.institution}
                onChange={(e) => setForm({ ...form, institution: e.target.value })}
              />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <Label htmlFor="degree">Degree</Label>
                <Input id="degree" value={form.degree ?? ''} onChange={(e) => setForm({ ...form, degree: e.target.value })} />
              </div>
              <div>
                <Label htmlFor="fieldOfStudy">Field of study</Label>
                <Input
                  id="fieldOfStudy"
                  value={form.fieldOfStudy ?? ''}
                  onChange={(e) => setForm({ ...form, fieldOfStudy: e.target.value })}
                />
              </div>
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
                  value={form.endDate ?? ''}
                  onChange={(e) => setForm({ ...form, endDate: e.target.value })}
                />
              </div>
            </div>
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
        title="Delete education entry?"
        description={`This will permanently remove "${deleteTarget?.institution}". This cannot be undone.`}
        onConfirm={handleDelete}
      />
    </div>
  )
}
