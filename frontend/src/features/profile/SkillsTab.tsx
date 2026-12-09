import { Pencil, Plus, Sparkles, Trash2, X } from 'lucide-react'
import { useState } from 'react'
import { skillApi, type SkillFilters } from '@/api/skill'
import type { LearningStatus, Skill, SkillInput } from '@/api/types'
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
import SkillImportDialog from './SkillImportDialog'

const LEVEL_LABELS = ['0 · Not Started', '1 · Beginner', '2 · Elementary', '3 · Intermediate', '4 · Advanced', '5 · Expert']
const LEARNING_STATUSES: LearningStatus[] = ['NOT_STARTED', 'IN_PROGRESS', 'COMPLETED']

const EMPTY_FORM: SkillInput = {
  name: '',
  category: '',
  currentLevel: 0,
  targetLevel: 3,
  learningStatus: 'NOT_STARTED',
  notes: '',
  learningGoal: '',
  targetDate: '',
  resources: [],
}

export default function SkillsTab() {
  const [filters, setFilters] = useState<SkillFilters>({})
  const { items, isLoading, error, reload } = useAsyncList(() => skillApi.list(filters), [filters.category, filters.currentLevel, filters.learningStatus])
  const { showSuccess, showError } = useToast()
  const [dialogOpen, setDialogOpen] = useState(false)
  const [editing, setEditing] = useState<Skill | null>(null)
  const [form, setForm] = useState<SkillInput>(EMPTY_FORM)
  const [formError, setFormError] = useState<string | null>(null)
  const [isSaving, setIsSaving] = useState(false)
  const [deleteTarget, setDeleteTarget] = useState<Skill | null>(null)

  function openCreate() {
    setEditing(null)
    setForm(EMPTY_FORM)
    setFormError(null)
    setDialogOpen(true)
  }

  function openEdit(item: Skill) {
    setEditing(item)
    setForm({
      name: item.name,
      category: item.category ?? '',
      currentLevel: item.currentLevel,
      targetLevel: item.targetLevel,
      learningStatus: item.learningStatus,
      notes: item.notes ?? '',
      learningGoal: item.learningGoal ?? '',
      targetDate: item.targetDate ?? '',
      resources: item.resources.map((r) => ({ title: r.title, url: r.url, notes: r.notes })),
    })
    setFormError(null)
    setDialogOpen(true)
  }

  function addResourceRow() {
    setForm((current) => ({ ...current, resources: [...current.resources, { title: '', url: '', notes: '' }] }))
  }

  function updateResourceRow(index: number, patch: Partial<SkillInput['resources'][number]>) {
    setForm((current) => ({
      ...current,
      resources: current.resources.map((resource, i) => (i === index ? { ...resource, ...patch } : resource)),
    }))
  }

  function removeResourceRow(index: number) {
    setForm((current) => ({ ...current, resources: current.resources.filter((_, i) => i !== index) }))
  }

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault()
    setFormError(null)
    setIsSaving(true)
    try {
      const payload: SkillInput = {
        ...form,
        category: form.category || null,
        notes: form.notes || null,
        learningGoal: form.learningGoal || null,
        targetDate: form.targetDate || null,
        resources: form.resources.filter((resource) => resource.title.trim().length > 0),
      }
      if (editing) {
        await skillApi.update(editing.id, payload)
        showSuccess('Skill updated.')
      } else {
        await skillApi.create(payload)
        showSuccess('Skill added.')
      }
      setDialogOpen(false)
      reload()
    } catch (err) {
      setFormError(err instanceof ApiError ? err.message : 'Could not save this skill.')
    } finally {
      setIsSaving(false)
    }
  }

  async function handleDelete() {
    if (!deleteTarget) return
    try {
      await skillApi.remove(deleteTarget.id)
      showSuccess('Skill deleted.')
      reload()
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not delete this skill.')
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-lg font-semibold text-foreground">Skills & Learning Tracker</h2>
        <div className="flex flex-wrap gap-2">
          <SkillImportDialog onImported={reload} />
          <Button size="sm" onClick={openCreate}>
            <Plus className="h-4 w-4" />
            Add skill
          </Button>
        </div>
      </div>

      <div className="flex flex-wrap gap-2">
        <Input
          placeholder="Filter by category…"
          className="w-48"
          value={filters.category ?? ''}
          onChange={(e) => setFilters({ ...filters, category: e.target.value || undefined })}
        />
        <Select
          value={filters.learningStatus ?? 'ALL'}
          onValueChange={(value) => setFilters({ ...filters, learningStatus: value === 'ALL' ? undefined : (value as LearningStatus) })}
        >
          <SelectTrigger className="w-48">
            <SelectValue placeholder="Learning status" />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value="ALL">All learning statuses</SelectItem>
            {LEARNING_STATUSES.map((status) => (
              <SelectItem key={status} value={status}>
                {status.replace('_', ' ')}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </div>

      {error && <p className="text-sm text-destructive">{error}</p>}

      {isLoading ? (
        <LoadingState label="Loading skills…" />
      ) : items.length === 0 && !error ? (
        <EmptyState icon={Sparkles} title="No skills added yet" description="Track what you know and what you want to learn next." />
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {items.map((item) => (
            <div key={item.id} className="rounded-lg border border-border bg-card p-4">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <p className="font-medium text-foreground">{item.name}</p>
                  {item.category && <p className="text-xs text-muted-foreground">{item.category}</p>}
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
              <div className="mt-2 flex items-center gap-2 text-xs">
                <Badge>{LEVEL_LABELS[item.currentLevel]}</Badge>
                <span className="text-muted-foreground">→ target {LEVEL_LABELS[item.targetLevel]}</span>
              </div>
              <Badge variant="outline" className="mt-2">
                {item.learningStatus.replace('_', ' ')}
              </Badge>
              {item.learningGoal && <p className="mt-2 text-sm text-foreground">{item.learningGoal}</p>}
              {item.targetDate && <p className="text-xs text-muted-foreground">Target date: {item.targetDate}</p>}
              {item.resources.length > 0 && (
                <ul className="mt-2 space-y-1 text-sm">
                  {item.resources.map((resource, i) => (
                    <li key={resource.id ?? i}>
                      {resource.url ? (
                        <a href={resource.url} target="_blank" rel="noreferrer" className="text-primary hover:underline">
                          {resource.title}
                        </a>
                      ) : (
                        resource.title
                      )}
                    </li>
                  ))}
                </ul>
              )}
              {item.relatedProjects.length > 0 && (
                <div className="mt-2 flex flex-wrap gap-1">
                  {item.relatedProjects.map((project) => (
                    <Badge key={project.id} variant="outline">
                      {project.name}
                    </Badge>
                  ))}
                </div>
              )}
            </div>
          ))}
        </div>
      )}

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-xl">
          <DialogHeader>
            <DialogTitle>{editing ? 'Edit skill' : 'Add skill'}</DialogTitle>
          </DialogHeader>
          <form onSubmit={handleSubmit} className="space-y-4">
            <div className="grid grid-cols-2 gap-3">
              <div>
                <Label htmlFor="skillName">Skill name</Label>
                <Input id="skillName" required value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
              </div>
              <div>
                <Label htmlFor="skillCategory">Category</Label>
                <Input
                  id="skillCategory"
                  placeholder="Framework, Language, Tool…"
                  value={form.category ?? ''}
                  onChange={(e) => setForm({ ...form, category: e.target.value })}
                />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <Label>Current level</Label>
                <Select value={String(form.currentLevel)} onValueChange={(value) => setForm({ ...form, currentLevel: Number(value) })}>
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {LEVEL_LABELS.map((label, level) => (
                      <SelectItem key={level} value={String(level)}>
                        {label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <div>
                <Label>Target level</Label>
                <Select value={String(form.targetLevel)} onValueChange={(value) => setForm({ ...form, targetLevel: Number(value) })}>
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {LEVEL_LABELS.map((label, level) => (
                      <SelectItem key={level} value={String(level)}>
                        {label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div>
              <Label>Learning status</Label>
              <Select value={form.learningStatus} onValueChange={(value) => setForm({ ...form, learningStatus: value as LearningStatus })}>
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {LEARNING_STATUSES.map((status) => (
                    <SelectItem key={status} value={status}>
                      {status.replace('_', ' ')}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <Label htmlFor="learningGoal">Learning goal</Label>
                <Input
                  id="learningGoal"
                  value={form.learningGoal ?? ''}
                  onChange={(e) => setForm({ ...form, learningGoal: e.target.value })}
                />
              </div>
              <div>
                <Label htmlFor="targetDate">Target date</Label>
                <Input
                  id="targetDate"
                  type="date"
                  value={form.targetDate ?? ''}
                  onChange={(e) => setForm({ ...form, targetDate: e.target.value })}
                />
              </div>
            </div>
            <div>
              <Label htmlFor="notes">Notes</Label>
              <Textarea id="notes" rows={2} value={form.notes ?? ''} onChange={(e) => setForm({ ...form, notes: e.target.value })} />
            </div>
            <div>
              <div className="flex items-center justify-between">
                <Label>Learning resources</Label>
                <Button type="button" variant="outline" size="sm" onClick={addResourceRow}>
                  <Plus className="h-3 w-3" />
                  Add
                </Button>
              </div>
              <div className="space-y-2">
                {form.resources.map((resource, index) => (
                  <div key={index} className="flex gap-2">
                    <Input
                      placeholder="Title"
                      value={resource.title}
                      onChange={(e) => updateResourceRow(index, { title: e.target.value })}
                    />
                    <Input
                      placeholder="URL"
                      value={resource.url ?? ''}
                      onChange={(e) => updateResourceRow(index, { url: e.target.value })}
                    />
                    <Button type="button" variant="ghost" size="sm" onClick={() => removeResourceRow(index)}>
                      <X className="h-4 w-4" />
                    </Button>
                  </div>
                ))}
              </div>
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
        title="Delete skill?"
        description={`This will permanently remove "${deleteTarget?.name}". This cannot be undone.`}
        onConfirm={handleDelete}
      />
    </div>
  )
}
