import { FolderGit2, Pencil, Plus, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { projectApi } from '@/api/project'
import { skillApi } from '@/api/skill'
import type { Project, ProjectInput, ProjectStatus, Skill } from '@/api/types'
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

const PROJECT_STATUSES: ProjectStatus[] = ['PLANNED', 'IN_PROGRESS', 'COMPLETED']

const EMPTY_FORM: ProjectInput = {
  name: '',
  description: '',
  status: 'IN_PROGRESS',
  techStack: '',
  architectureNotes: '',
  responsibilities: '',
  challenges: '',
  evidenceUrl: '',
  demoUrl: '',
  relatedSkillIds: [],
}

export default function PortfolioTab() {
  const { items, isLoading, error, reload } = useAsyncList(() => projectApi.list())
  const { showSuccess, showError } = useToast()
  const [allSkills, setAllSkills] = useState<Skill[]>([])
  const [dialogOpen, setDialogOpen] = useState(false)
  const [editing, setEditing] = useState<Project | null>(null)
  const [form, setForm] = useState<ProjectInput>(EMPTY_FORM)
  const [formError, setFormError] = useState<string | null>(null)
  const [isSaving, setIsSaving] = useState(false)
  const [deleteTarget, setDeleteTarget] = useState<Project | null>(null)

  useEffect(() => {
    skillApi.list().then(setAllSkills).catch(() => setAllSkills([]))
  }, [])

  function openCreate() {
    setEditing(null)
    setForm(EMPTY_FORM)
    setFormError(null)
    setDialogOpen(true)
  }

  function openEdit(item: Project) {
    setEditing(item)
    setForm({
      name: item.name,
      description: item.description ?? '',
      status: item.status,
      techStack: item.techStack ?? '',
      architectureNotes: item.architectureNotes ?? '',
      responsibilities: item.responsibilities ?? '',
      challenges: item.challenges ?? '',
      evidenceUrl: item.evidenceUrl ?? '',
      demoUrl: item.demoUrl ?? '',
      relatedSkillIds: item.relatedSkills.map((skill) => skill.id),
    })
    setFormError(null)
    setDialogOpen(true)
  }

  function toggleSkill(skillId: number) {
    setForm((current) => ({
      ...current,
      relatedSkillIds: current.relatedSkillIds.includes(skillId)
        ? current.relatedSkillIds.filter((id) => id !== skillId)
        : [...current.relatedSkillIds, skillId],
    }))
  }

  async function handleSubmit(event: React.FormEvent) {
    event.preventDefault()
    setFormError(null)
    setIsSaving(true)
    try {
      const payload: ProjectInput = {
        ...form,
        description: form.description || null,
        techStack: form.techStack || null,
        architectureNotes: form.architectureNotes || null,
        responsibilities: form.responsibilities || null,
        challenges: form.challenges || null,
        evidenceUrl: form.evidenceUrl || null,
        demoUrl: form.demoUrl || null,
      }
      if (editing) {
        await projectApi.update(editing.id, payload)
        showSuccess('Project updated.')
      } else {
        await projectApi.create(payload)
        showSuccess('Project added.')
      }
      setDialogOpen(false)
      reload()
    } catch (err) {
      setFormError(err instanceof ApiError ? err.message : 'Could not save this project.')
    } finally {
      setIsSaving(false)
    }
  }

  async function handleDelete() {
    if (!deleteTarget) return
    try {
      await projectApi.remove(deleteTarget.id)
      showSuccess('Project deleted.')
      reload()
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not delete this project.')
    }
  }

  if (isLoading) return <LoadingState label="Loading portfolio…" />

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <h2 className="text-lg font-semibold text-foreground">Developer Portfolio</h2>
        <Button size="sm" onClick={openCreate}>
          <Plus className="h-4 w-4" />
          Add project
        </Button>
      </div>

      {error && <p className="text-sm text-destructive">{error}</p>}

      {items.length === 0 && !error ? (
        <EmptyState icon={FolderGit2} title="No projects added yet" description="Showcase projects that back up your skills." />
      ) : (
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {items.map((item) => (
            <div key={item.id} className="rounded-lg border border-border bg-card p-4">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <p className="font-medium text-foreground">{item.name}</p>
                  <Badge variant="outline" className="mt-1">
                    {item.status.replace('_', ' ')}
                  </Badge>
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
              {item.description && <p className="mt-2 text-sm text-foreground">{item.description}</p>}
              {item.techStack && <p className="mt-2 text-xs text-muted-foreground">{item.techStack}</p>}
              {item.relatedSkills.length > 0 && (
                <div className="mt-2 flex flex-wrap gap-1">
                  {item.relatedSkills.map((skill) => (
                    <Badge key={skill.id}>{skill.name}</Badge>
                  ))}
                </div>
              )}
              <div className="mt-3 flex gap-3 text-sm">
                {item.evidenceUrl && (
                  <a href={item.evidenceUrl} target="_blank" rel="noreferrer" className="text-primary hover:underline">
                    GitHub
                  </a>
                )}
                {item.demoUrl && (
                  <a href={item.demoUrl} target="_blank" rel="noreferrer" className="text-primary hover:underline">
                    Demo
                  </a>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>{editing ? 'Edit project' : 'Add project'}</DialogTitle>
          </DialogHeader>
          <form onSubmit={handleSubmit} className="space-y-4">
            <div className="grid grid-cols-2 gap-3">
              <div>
                <Label htmlFor="name">Project name</Label>
                <Input id="name" required value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
              </div>
              <div>
                <Label>Status</Label>
                <Select value={form.status} onValueChange={(value) => setForm({ ...form, status: value as ProjectStatus })}>
                  <SelectTrigger>
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    {PROJECT_STATUSES.map((status) => (
                      <SelectItem key={status} value={status}>
                        {status.replace('_', ' ')}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div>
              <Label htmlFor="description">Description</Label>
              <Textarea id="description" rows={2} value={form.description ?? ''} onChange={(e) => setForm({ ...form, description: e.target.value })} />
            </div>
            <div>
              <Label htmlFor="techStack">Tech stack</Label>
              <Input
                id="techStack"
                placeholder="Spring Boot, React, PostgreSQL"
                value={form.techStack ?? ''}
                onChange={(e) => setForm({ ...form, techStack: e.target.value })}
              />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <Label htmlFor="architectureNotes">Architecture</Label>
                <Textarea
                  id="architectureNotes"
                  rows={2}
                  value={form.architectureNotes ?? ''}
                  onChange={(e) => setForm({ ...form, architectureNotes: e.target.value })}
                />
              </div>
              <div>
                <Label htmlFor="responsibilities">Your responsibilities</Label>
                <Textarea
                  id="responsibilities"
                  rows={2}
                  value={form.responsibilities ?? ''}
                  onChange={(e) => setForm({ ...form, responsibilities: e.target.value })}
                />
              </div>
            </div>
            <div>
              <Label htmlFor="challenges">Technical challenges & solutions</Label>
              <Textarea
                id="challenges"
                rows={2}
                value={form.challenges ?? ''}
                onChange={(e) => setForm({ ...form, challenges: e.target.value })}
              />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <Label htmlFor="evidenceUrl">GitHub URL</Label>
                <Input
                  id="evidenceUrl"
                  type="url"
                  value={form.evidenceUrl ?? ''}
                  onChange={(e) => setForm({ ...form, evidenceUrl: e.target.value })}
                />
              </div>
              <div>
                <Label htmlFor="demoUrl">Demo URL</Label>
                <Input id="demoUrl" type="url" value={form.demoUrl ?? ''} onChange={(e) => setForm({ ...form, demoUrl: e.target.value })} />
              </div>
            </div>
            {allSkills.length > 0 && (
              <div>
                <Label>Related skills</Label>
                <div className="flex flex-wrap gap-2">
                  {allSkills.map((skill) => {
                    const selected = form.relatedSkillIds.includes(skill.id)
                    return (
                      <button
                        key={skill.id}
                        type="button"
                        onClick={() => toggleSkill(skill.id)}
                        className={`rounded-full border px-3 py-1 text-xs font-medium transition-colors ${
                          selected
                            ? 'border-primary bg-primary text-primary-foreground'
                            : 'border-border bg-card text-muted-foreground hover:bg-muted'
                        }`}
                      >
                        {skill.name}
                      </button>
                    )
                  })}
                </div>
              </div>
            )}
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
        title="Delete project?"
        description={`This will permanently remove "${deleteTarget?.name}". This cannot be undone.`}
        onConfirm={handleDelete}
      />
    </div>
  )
}
