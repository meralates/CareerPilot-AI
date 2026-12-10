import { Pencil, Plus, Sparkles, Target, Trash2, X } from 'lucide-react'
import { useState } from 'react'
import { skillApi } from '@/api/skill'
import type { LearningGoalInput, LearningStatus, Skill, SkillInput } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { ConfirmDialog } from '@/components/ui/confirm-dialog'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { EmptyState } from '@/components/ui/empty-state'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { LoadingState } from '@/components/ui/spinner'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { Textarea } from '@/components/ui/textarea'
import { useToast } from '@/components/ui/toast'
import { ApiError } from '@/lib/apiClient'
import { formatIsoDate } from '@/lib/istanbul'
import { useAsyncList } from '@/lib/useAsyncList'
import SkillImportDialog from './SkillImportDialog'

const LEVEL_LABELS = ['0 · Not Started', '1 · Beginner', '2 · Elementary', '3 · Intermediate', '4 · Advanced', '5 · Expert']
const LEARNING_STATUSES: LearningStatus[] = ['NOT_STARTED', 'IN_PROGRESS', 'COMPLETED']

function LevelSelect({ value, onChange, label }: { value: number; onChange: (v: number) => void; label: string }) {
  return (
    <div>
      <Label>{label}</Label>
      <Select value={String(value)} onValueChange={(v) => onChange(Number(v))}>
        <SelectTrigger>
          <SelectValue />
        </SelectTrigger>
        <SelectContent>
          {LEVEL_LABELS.map((text, level) => (
            <SelectItem key={level} value={String(level)}>
              {text}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
    </div>
  )
}

const EMPTY_SKILL: SkillInput = { name: '', category: '', currentLevel: 0, notes: '' }

/** An unexpected response becomes the error state instead of crashing the page. */
async function loadSkills(): Promise<Skill[]> {
  const data: unknown = await skillApi.list()
  if (!Array.isArray(data)) throw new Error('Unexpected skills response')
  return (data as (Partial<Skill> | null)[])
    .filter((s): s is Skill => typeof s?.id === 'number' && typeof s.name === 'string')
    .map((s) => ({
      ...s,
      currentLevel: s.currentLevel ?? 0,
      learningStatus: s.learningStatus ?? 'NOT_STARTED',
      resources: s.resources ?? [],
      relatedProjects: s.relatedProjects ?? [],
    }))
}

export default function SkillsTab() {
  const { items, isLoading, error, reload } = useAsyncList(loadSkills, [])
  const { showSuccess, showError } = useToast()
  const [categoryFilter, setCategoryFilter] = useState('')
  const [search, setSearch] = useState('')

  const [skillDialog, setSkillDialog] = useState(false)
  const [editing, setEditing] = useState<Skill | null>(null)
  const [form, setForm] = useState<SkillInput>(EMPTY_SKILL)
  const [formError, setFormError] = useState<string | null>(null)
  const [isSaving, setIsSaving] = useState(false)
  const [deleteTarget, setDeleteTarget] = useState<Skill | null>(null)

  const [goalSkill, setGoalSkill] = useState<Skill | null>(null)
  const [goalForm, setGoalForm] = useState<LearningGoalInput>({ targetLevel: 3, learningStatus: 'NOT_STARTED', resources: [] })
  const [goalError, setGoalError] = useState<string | null>(null)
  const [removeGoalTarget, setRemoveGoalTarget] = useState<Skill | null>(null)

  const goals = items.filter((s) => s.learningGoalActive)
  const categories = [...new Set(items.map((s) => s.category).filter((c): c is string => Boolean(c)))].sort()
  const shown = items.filter(
    (s) => (!categoryFilter || s.category === categoryFilter) && s.name.toLowerCase().includes(search.trim().toLowerCase()),
  )

  function openCreate() {
    setEditing(null)
    setForm(EMPTY_SKILL)
    setFormError(null)
    setSkillDialog(true)
  }

  function openEdit(item: Skill) {
    setEditing(item)
    setForm({ name: item.name, category: item.category ?? '', currentLevel: item.currentLevel, notes: item.notes ?? '' })
    setFormError(null)
    setSkillDialog(true)
  }

  async function saveSkill(event: React.FormEvent) {
    event.preventDefault()
    setFormError(null)
    setIsSaving(true)
    const payload: SkillInput = { ...form, category: form.category || null, notes: form.notes || null }
    try {
      if (editing) {
        await skillApi.update(editing.id, payload)
        showSuccess('Skill updated.')
      } else {
        await skillApi.create(payload)
        showSuccess('Skill added.')
      }
      setSkillDialog(false)
      reload()
    } catch (err) {
      setFormError(err instanceof ApiError ? err.message : 'Could not save this skill.')
    } finally {
      setIsSaving(false)
    }
  }

  async function deleteSkill() {
    if (!deleteTarget) return
    try {
      await skillApi.remove(deleteTarget.id)
      showSuccess('Skill deleted.')
      reload()
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not delete this skill.')
    }
  }

  function openGoal(skill: Skill) {
    setGoalSkill(skill)
    setGoalError(null)
    setGoalForm({
      targetLevel: skill.learningGoalActive ? skill.targetLevel : Math.min(5, skill.currentLevel + 1),
      learningStatus: skill.learningGoalActive ? skill.learningStatus : 'NOT_STARTED',
      learningObjective: skill.learningGoal ?? '',
      targetDate: skill.targetDate ?? '',
      resources: skill.resources.map((r) => ({ title: r.title, url: r.url, notes: r.notes })),
    })
  }

  async function saveGoal(event: React.FormEvent) {
    event.preventDefault()
    if (!goalSkill) return
    setGoalError(null)
    setIsSaving(true)
    try {
      await skillApi.saveLearningGoal(goalSkill.id, {
        ...goalForm,
        learningObjective: goalForm.learningObjective || null,
        targetDate: goalForm.targetDate || null,
        resources: goalForm.resources.filter((r) => r.title.trim()),
      })
      showSuccess('Learning goal saved.')
      setGoalSkill(null)
      reload()
    } catch (err) {
      setGoalError(err instanceof ApiError ? err.message : 'Could not save this learning goal.')
    } finally {
      setIsSaving(false)
    }
  }

  async function removeGoal() {
    if (!removeGoalTarget) return
    try {
      await skillApi.removeLearningGoal(removeGoalTarget.id)
      showSuccess('Learning goal removed. The skill and its level are unchanged.')
      reload()
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not remove this learning goal.')
    }
  }

  function setResource(index: number, patch: Partial<LearningGoalInput['resources'][number]>) {
    setGoalForm((c) => ({ ...c, resources: c.resources.map((r, i) => (i === index ? { ...r, ...patch } : r)) }))
  }

  return (
    <div className="space-y-4">
      {error && <p role="alert" className="text-sm text-destructive">{error}</p>}
      <Tabs defaultValue="skills">
        <TabsList>
          <TabsTrigger value="skills">My Skills ({items.length})</TabsTrigger>
          <TabsTrigger value="goals">Learning Goals ({goals.length})</TabsTrigger>
        </TabsList>

        <TabsContent value="skills" className="space-y-4 pt-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex flex-wrap gap-2">
              <Input placeholder="Search skills…" aria-label="Search skills" className="w-48" value={search} onChange={(e) => setSearch(e.target.value)} />
              <select
                aria-label="Category filter"
                className="h-9 rounded-md border border-input bg-card px-2 text-sm text-foreground"
                value={categoryFilter}
                onChange={(e) => setCategoryFilter(e.target.value)}
              >
                <option value="">All categories</option>
                {categories.map((c) => (
                  <option key={c} value={c}>
                    {c}
                  </option>
                ))}
              </select>
            </div>
            <div className="flex flex-wrap gap-2">
              <SkillImportDialog onImported={reload} />
              <Button size="sm" onClick={openCreate}>
                <Plus className="h-4 w-4" />
                Add skill
              </Button>
            </div>
          </div>
          {isLoading ? (
            <LoadingState label="Loading skills…" />
          ) : error && items.length === 0 ? null : shown.length === 0 ? (
            <EmptyState
              icon={Sparkles}
              title={items.length === 0 ? 'No skills yet' : 'No skills match these filters'}
              description={items.length === 0 ? 'Add the skills you have and rate your current level, or import them from JSON.' : undefined}
            />
          ) : (
            <div className="overflow-x-auto rounded-lg border border-border bg-card">
              <table className="w-full text-sm">
                <thead className="border-b border-border bg-muted text-left text-xs uppercase text-muted-foreground">
                  <tr>
                    <th className="px-3 py-2 font-medium">Skill name</th>
                    <th className="px-3 py-2 font-medium">Category</th>
                    <th className="px-3 py-2 font-medium">Current level</th>
                    <th className="px-3 py-2 font-medium">Learning goal</th>
                    <th className="px-3 py-2 text-right font-medium">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {shown.map((item) => (
                    <tr key={item.id} className="border-b border-border last:border-0 hover:bg-muted">
                      <td className="px-3 py-1.5">
                        <p className="font-medium text-foreground">{item.name}</p>
                        {(item.notes || item.relatedProjects.length > 0) && (
                          <p
                            className="max-w-56 truncate text-xs text-muted-foreground"
                            title={[item.notes, ...item.relatedProjects.map((p) => p.name)].filter(Boolean).join(' · ')}
                          >
                            {[item.notes, ...item.relatedProjects.map((p) => p.name)].filter(Boolean).join(' · ')}
                          </p>
                        )}
                      </td>
                      <td className="px-3 py-1.5 text-muted-foreground">{item.category || '—'}</td>
                      <td className="px-3 py-1.5">
                        <div className="flex items-center gap-2" title={LEVEL_LABELS[item.currentLevel]}>
                          <span className="flex gap-0.5" aria-hidden="true">
                            {[1, 2, 3, 4, 5].map((step) => (
                              <span key={step} className={`h-1.5 w-3 rounded-full ${step <= item.currentLevel ? 'bg-primary' : 'bg-secondary'}`} />
                            ))}
                          </span>
                          <span className="text-xs text-muted-foreground">{item.currentLevel}/5</span>
                        </div>
                      </td>
                      <td className="px-3 py-1.5">
                        {item.learningGoalActive ? (
                          <Badge variant="outline">{item.learningStatus.replace('_', ' ')}</Badge>
                        ) : (
                          <Button variant="outline" size="sm" onClick={() => openGoal(item)}>
                            <Target className="h-4 w-4" />
                            Create Learning Goal
                          </Button>
                        )}
                      </td>
                      <td className="whitespace-nowrap px-3 py-1.5 text-right">
                        <Button variant="ghost" size="sm" onClick={() => openEdit(item)} aria-label={`Edit ${item.name}`}>
                          <Pencil className="h-4 w-4" />
                        </Button>
                        <Button variant="ghost" size="sm" onClick={() => setDeleteTarget(item)} aria-label={`Delete ${item.name}`}>
                          <Trash2 className="h-4 w-4 text-destructive" />
                        </Button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </TabsContent>

        <TabsContent value="goals" className="space-y-4 pt-4">
          {isLoading ? (
            <LoadingState label="Loading learning goals…" />
          ) : error && items.length === 0 ? null : goals.length === 0 ? (
            <EmptyState
              icon={Target}
              title="No learning goals yet"
              description="Pick a skill you specifically want to improve in My Skills and choose Create Learning Goal."
            />
          ) : (
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
              {goals.map((item) => (
                <div key={item.id} className="rounded-lg border border-border bg-card p-4">
                  <div className="flex items-start justify-between gap-2">
                    <p className="font-medium text-foreground">{item.name}</p>
                    <div className="flex shrink-0 gap-1">
                      <Button variant="ghost" size="sm" onClick={() => openGoal(item)} aria-label={`Edit goal ${item.name}`}>
                        <Pencil className="h-4 w-4" />
                      </Button>
                      <Button variant="ghost" size="sm" onClick={() => setRemoveGoalTarget(item)} aria-label={`Remove goal ${item.name}`}>
                        <Trash2 className="h-4 w-4 text-destructive" />
                      </Button>
                    </div>
                  </div>
                  <p className="mt-1 text-xs text-muted-foreground">
                    Level {item.currentLevel} → target {item.targetLevel}
                  </p>
                  <Badge variant="outline" className="mt-2">
                    {item.learningStatus.replace('_', ' ')}
                  </Badge>
                  {item.learningGoal && <p className="mt-2 text-sm text-foreground">{item.learningGoal}</p>}
                  {item.targetDate && <p className="text-xs text-muted-foreground">Target date: {formatIsoDate(item.targetDate)}</p>}
                  {item.resources.length > 0 && (
                    <ul className="mt-2 space-y-1 text-sm">
                      {item.resources.map((r, i) => (
                        <li key={r.id ?? i}>
                          {r.url ? (
                            <a href={r.url} target="_blank" rel="noreferrer" className="text-primary hover:underline">
                              {r.title}
                            </a>
                          ) : (
                            r.title
                          )}
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              ))}
            </div>
          )}
        </TabsContent>
      </Tabs>

      <Dialog open={skillDialog} onOpenChange={setSkillDialog}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>{editing ? 'Edit skill' : 'Add skill'}</DialogTitle>
          </DialogHeader>
          <form onSubmit={saveSkill} className="space-y-4">
            <div>
              <Label htmlFor="skillName">Skill name</Label>
              <Input id="skillName" required value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
            </div>
            <div>
              <Label htmlFor="skillCategory">Category</Label>
              <Input id="skillCategory" placeholder="Framework, Language, Tool…" value={form.category ?? ''} onChange={(e) => setForm({ ...form, category: e.target.value })} />
            </div>
            <LevelSelect label="Current level" value={form.currentLevel} onChange={(v) => setForm({ ...form, currentLevel: v })} />
            <div>
              <Label htmlFor="notes">Notes</Label>
              <Textarea id="notes" rows={2} value={form.notes ?? ''} onChange={(e) => setForm({ ...form, notes: e.target.value })} />
            </div>
            {formError && <p className="text-sm text-destructive">{formError}</p>}
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setSkillDialog(false)}>
                Cancel
              </Button>
              <Button type="submit" disabled={isSaving}>
                {isSaving ? 'Saving…' : 'Save'}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={goalSkill !== null} onOpenChange={(open) => !open && setGoalSkill(null)}>
        <DialogContent className="max-h-[90vh] max-w-xl overflow-y-auto">
          <DialogHeader>
            <DialogTitle>Learning goal: {goalSkill?.name}</DialogTitle>
            <DialogDescription>Completing a goal never changes your skill level — you update that yourself.</DialogDescription>
          </DialogHeader>
          <form onSubmit={saveGoal} className="space-y-4">
            <div className="grid grid-cols-2 gap-3">
              <LevelSelect label="Target level" value={goalForm.targetLevel} onChange={(v) => setGoalForm({ ...goalForm, targetLevel: v })} />
              <div>
                <Label>Learning status</Label>
                <Select value={goalForm.learningStatus} onValueChange={(v) => setGoalForm({ ...goalForm, learningStatus: v as LearningStatus })}>
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {LEARNING_STATUSES.map((s) => (
                      <SelectItem key={s} value={s}>
                        {s.replace('_', ' ')}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div>
              <Label htmlFor="objective">Learning objective</Label>
              <Input id="objective" value={goalForm.learningObjective ?? ''} onChange={(e) => setGoalForm({ ...goalForm, learningObjective: e.target.value })} />
            </div>
            <div>
              <Label htmlFor="targetDate">Target date</Label>
              <Input id="targetDate" type="date" value={goalForm.targetDate ?? ''} onChange={(e) => setGoalForm({ ...goalForm, targetDate: e.target.value })} />
            </div>
            <div>
              <div className="flex items-center justify-between">
                <Label>Learning resources</Label>
                <Button type="button" variant="outline" size="sm" onClick={() => setGoalForm({ ...goalForm, resources: [...goalForm.resources, { title: '', url: '', notes: '' }] })}>
                  <Plus className="h-3 w-3" />
                  Add
                </Button>
              </div>
              <div className="space-y-2">
                {goalForm.resources.map((r, i) => (
                  <div key={i} className="flex gap-2">
                    <Input placeholder="Title" value={r.title} onChange={(e) => setResource(i, { title: e.target.value })} />
                    <Input placeholder="URL" value={r.url ?? ''} onChange={(e) => setResource(i, { url: e.target.value })} />
                    <Button type="button" variant="ghost" size="sm" aria-label="Remove resource" onClick={() => setGoalForm({ ...goalForm, resources: goalForm.resources.filter((_, j) => j !== i) })}>
                      <X className="h-4 w-4" />
                    </Button>
                  </div>
                ))}
              </div>
            </div>
            {goalError && <p className="text-sm text-destructive">{goalError}</p>}
            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setGoalSkill(null)}>
                Cancel
              </Button>
              <Button type="submit" disabled={isSaving}>
                {isSaving ? 'Saving…' : 'Save goal'}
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
        onConfirm={deleteSkill}
      />
      <ConfirmDialog
        open={removeGoalTarget !== null}
        onOpenChange={(open) => !open && setRemoveGoalTarget(null)}
        title="Remove learning goal?"
        description={`"${removeGoalTarget?.name}" stays in My Skills with its current level; only the goal and its resources are removed.`}
        onConfirm={removeGoal}
      />
    </div>
  )
}
