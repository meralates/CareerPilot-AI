import { AlertTriangle, ArrowLeft, Compass, Pencil, Plus, RefreshCw, Trash2 } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { bulkJobAnalysisApi } from '@/api/bulkJobAnalysis'
import { roadmapsApi } from '@/api/roadmaps'
import { skillApi } from '@/api/skill'
import type {
  JobPostingAnalysisStatus,
  MonthlyPlan,
  PracticalTask,
  Roadmap,
  RoadmapLifecycle,
  RoadmapSummary,
  Skill,
  TaskPriority,
} from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { ConfirmDialog } from '@/components/ui/confirm-dialog'
import { EmptyState } from '@/components/ui/empty-state'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { LoadingState } from '@/components/ui/spinner'
import { Textarea } from '@/components/ui/textarea'
import { ApiError } from '@/lib/apiClient'

function errorMessage(err: unknown): string {
  if (err instanceof ApiError) {
    if (err.status === 503) return 'AI is not configured yet. Set OPENROUTER_API_KEY and OPENROUTER_MODEL on the backend to enable this feature.'
    if (err.status === 429) return 'Too many AI requests right now. Please wait a moment and try again.'
    if (err.status === 504) return 'The AI request timed out. Please try again.'
    if (err.status === 502) return 'The AI response could not be processed. Please try again.'
    return err.message
  }
  return 'Something went wrong.'
}

const selectClass =
  'h-10 w-full rounded-md border border-input bg-card px-3 text-sm text-foreground outline-none focus:border-ring focus:ring-1 focus:ring-ring'
const TABS: { value: RoadmapLifecycle; label: string }[] = [
  { value: 'ACTIVE', label: 'Active' },
  { value: 'COMPLETED', label: 'Completed' },
  { value: 'ARCHIVED', label: 'Archived' },
]

type View = { kind: 'list' } | { kind: 'create' } | { kind: 'detail'; id: number }

export function RoadmapSection() {
  const [view, setView] = useState<View>({ kind: 'list' })
  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <h2 className="flex items-center gap-2 text-lg font-semibold text-foreground">
          <Compass className="h-5 w-5 text-primary" />
          Career Roadmaps
        </h2>
        {view.kind === 'list' && (
          <Button size="sm" onClick={() => setView({ kind: 'create' })}>
            <Plus className="h-4 w-4" />
            New roadmap
          </Button>
        )}
        {view.kind !== 'list' && (
          <Button variant="outline" size="sm" onClick={() => setView({ kind: 'list' })}>
            <ArrowLeft className="h-4 w-4" />
            All roadmaps
          </Button>
        )}
      </div>
      {view.kind === 'list' && <RoadmapList onOpen={(id) => setView({ kind: 'detail', id })} onCreate={() => setView({ kind: 'create' })} />}
      {view.kind === 'create' && <RoadmapCreateForm onCreated={(id) => setView({ kind: 'detail', id })} />}
      {view.kind === 'detail' && <RoadmapDetail id={view.id} onDeleted={() => setView({ kind: 'list' })} />}
    </div>
  )
}

function RoadmapList({ onOpen, onCreate }: { onOpen: (id: number) => void; onCreate: () => void }) {
  const [tab, setTab] = useState<RoadmapLifecycle>('ACTIVE')
  const [items, setItems] = useState<RoadmapSummary[] | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    let cancelled = false
    roadmapsApi
      .list(tab)
      .then((r) => !cancelled && (setItems(r), setError('')))
      .catch((e) => !cancelled && setError(errorMessage(e)))
    return () => {
      cancelled = true
    }
  }, [tab])

  return (
    <div className="space-y-3">
      <div role="tablist" className="flex gap-1 rounded-lg bg-secondary p-1">
        {TABS.map((t) => (
          <button
            key={t.value}
            role="tab"
            aria-selected={tab === t.value}
            onClick={() => {
              setItems(null)
              setTab(t.value)
            }}
            className={`flex-1 rounded-md px-3 py-1.5 text-sm font-medium ${tab === t.value ? 'bg-card text-foreground shadow-sm' : 'text-muted-foreground'}`}
          >
            {t.label}
          </button>
        ))}
      </div>
      {error && <p className="text-sm text-destructive">{error}</p>}
      {!error && items === null && <LoadingState label="Loading roadmaps…" />}
      {items && items.length === 0 && (
        <EmptyState
          icon={Compass}
          title={tab === 'ACTIVE' ? 'No active roadmap' : `No ${tab.toLowerCase()} roadmaps`}
          description="Create a plan by hand or let AI draft one from the skills you choose. You stay in control of every task."
          action={tab === 'ACTIVE' ? <Button onClick={onCreate}>Create a roadmap</Button> : undefined}
        />
      )}
      {items?.map((r) => (
        <button
          key={r.id}
          onClick={() => onOpen(r.id)}
          className="w-full rounded-lg border border-border bg-card p-4 text-left hover:bg-secondary"
        >
          <div className="flex flex-wrap items-center justify-between gap-2">
            <p className="font-medium text-foreground">{r.title}</p>
            <div className="flex gap-1">
              <Badge variant="outline">{r.origin === 'AI' ? 'AI generated' : 'Manual'}</Badge>
              <Badge>{r.horizonMonths} mo</Badge>
            </div>
          </div>
          <p className="text-sm text-muted-foreground">{r.targetRole}</p>
          <ProgressBar value={r.progressPercentage} done={r.completedTaskCount} total={r.totalTaskCount} />
        </button>
      ))}
    </div>
  )
}

function ProgressBar({ value, done, total }: { value: number | null; done: number; total: number }) {
  return (
    <div className="mt-2">
      <div className="flex justify-between text-xs text-muted-foreground">
        <span>Progress</span>
        <span>
          {done}/{total} tasks
        </span>
      </div>
      <div className="mt-1 h-2 w-full rounded-full bg-secondary">
        <div className="h-2 rounded-full bg-primary" style={{ width: `${value ?? 0}%` }} />
      </div>
    </div>
  )
}

interface PickedSkill {
  skillId: number
  name: string
  desiredLevel: number
}

function RoadmapCreateForm({ onCreated }: { onCreated: (id: number) => void }) {
  const [title, setTitle] = useState('')
  const [role, setRole] = useState('')
  const [preset, setPreset] = useState('3')
  const [custom, setCustom] = useState('4')
  const [hours, setHours] = useState('')
  const [startDate, setStartDate] = useState('')
  const [objectives, setObjectives] = useState('')
  const [skills, setSkills] = useState<Skill[]>([])
  const [picked, setPicked] = useState<Record<number, PickedSkill>>({})
  const [jobs, setJobs] = useState<JobPostingAnalysisStatus[]>([])
  const [jobIds, setJobIds] = useState<Set<number>>(new Set())
  const [busy, setBusy] = useState<'manual' | 'ai' | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    skillApi.list().then(setSkills).catch(() => undefined)
    bulkJobAnalysisApi.candidates().then((c) => setJobs(c.filter((j) => j.hasAnalysis && j.saved !== false))).catch(() => undefined)
  }, [])

  const duration = preset === 'custom' ? Number(custom) : Number(preset)

  function toggleSkill(s: Skill) {
    setPicked((cur) => {
      const next = { ...cur }
      if (next[s.id]) delete next[s.id]
      else next[s.id] = { skillId: s.id, name: s.name, desiredLevel: Math.min(5, Math.max(s.currentLevel + 1, s.targetLevel || 0, 1)) }
      return next
    })
  }

  async function submit(mode: 'manual' | 'ai') {
    setError('')
    if (!title.trim() || !role.trim()) return setError('Title and target role are required.')
    if (!Number.isInteger(duration) || duration < 1 || duration > 24) return setError('Duration must be between 1 and 24 months.')
    const params = {
      title: title.trim(),
      targetRole: role.trim(),
      durationMonths: duration,
      weeklyStudyHours: hours ? Number(hours) : null,
      startDate: startDate || null,
      personalObjectives: objectives.trim() || null,
      skills: Object.values(picked).map((p) => ({ skillId: p.skillId, desiredLevel: p.desiredLevel })),
      jobPostingIds: [...jobIds],
    }
    setBusy(mode)
    try {
      const created = mode === 'manual' ? await roadmapsApi.createManual(params) : await roadmapsApi.generate(params)
      onCreated(created.id)
    } catch (e) {
      setError(errorMessage(e))
    } finally {
      setBusy(null)
    }
  }

  return (
    <div className="space-y-4 rounded-lg border border-border bg-card p-4">
      <div className="grid gap-3 sm:grid-cols-2">
        <div className="space-y-1">
          <Label htmlFor="rm-title">Roadmap title</Label>
          <Input id="rm-title" value={title} onChange={(e) => setTitle(e.target.value)} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="rm-role">Target role</Label>
          <Input id="rm-role" value={role} onChange={(e) => setRole(e.target.value)} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="rm-duration">Duration</Label>
          <select id="rm-duration" className={selectClass} value={preset} onChange={(e) => setPreset(e.target.value)}>
            <option value="1">1 month</option>
            <option value="2">2 months</option>
            <option value="3">3 months</option>
            <option value="6">6 months</option>
            <option value="custom">Custom…</option>
          </select>
          {preset === 'custom' && (
            <Input aria-label="Custom duration in months" type="number" min={1} max={24} value={custom} onChange={(e) => setCustom(e.target.value)} />
          )}
        </div>
        <div className="space-y-1">
          <Label htmlFor="rm-hours">Weekly study hours</Label>
          <Input id="rm-hours" type="number" min={1} max={80} value={hours} onChange={(e) => setHours(e.target.value)} />
        </div>
        <div className="space-y-1">
          <Label htmlFor="rm-start">Start date</Label>
          <Input id="rm-start" type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} />
        </div>
      </div>

      <div className="space-y-1">
        <Label htmlFor="rm-obj">Personal objectives</Label>
        <Textarea id="rm-obj" rows={2} value={objectives} onChange={(e) => setObjectives(e.target.value)} />
      </div>

      <div className="space-y-2">
        <Label>Skills to focus on</Label>
        <p className="text-xs text-muted-foreground">
          Only the skills you select become roadmap targets. Anything unselected is used as background context only.
        </p>
        {skills.length === 0 ? (
          <p className="text-sm text-muted-foreground">No skills in your inventory yet — add some in the Skills tab, or create the roadmap without any.</p>
        ) : (
          <div className="max-h-56 space-y-1 overflow-y-auto rounded-lg border border-border p-2">
            {skills.map((s) => (
              <div key={s.id} className="flex items-center justify-between gap-2 rounded-md px-2 py-1 text-sm hover:bg-secondary">
                <label className="flex items-center gap-2">
                  <input type="checkbox" className="h-4 w-4 accent-primary" checked={!!picked[s.id]} onChange={() => toggleSkill(s)} />
                  <span>{s.name}</span>
                  <span className="text-xs text-muted-foreground">level {s.currentLevel}</span>
                </label>
                {picked[s.id] && (
                  <select
                    aria-label={`Desired level for ${s.name}`}
                    className="h-8 rounded-md border border-input bg-card px-2 text-xs"
                    value={picked[s.id].desiredLevel}
                    onChange={(e) => setPicked((c) => ({ ...c, [s.id]: { ...c[s.id], desiredLevel: Number(e.target.value) } }))}
                  >
                    {[1, 2, 3, 4, 5].map((l) => (
                      <option key={l} value={l}>
                        target {l}
                      </option>
                    ))}
                  </select>
                )}
              </div>
            ))}
          </div>
        )}
      </div>

      {jobs.length > 0 && (
        <div className="space-y-2">
          <Label>Job analysis context (optional, AI only)</Label>
          <div className="max-h-36 space-y-1 overflow-y-auto rounded-lg border border-border p-2">
            {jobs.map((j) => (
              <label key={j.jobPostingId} className="flex items-center gap-2 rounded-md px-2 py-1 text-sm hover:bg-secondary">
                <input
                  type="checkbox"
                  className="h-4 w-4 accent-primary"
                  checked={jobIds.has(j.jobPostingId)}
                  onChange={() =>
                    setJobIds((c) => {
                      const n = new Set(c)
                      if (n.has(j.jobPostingId)) n.delete(j.jobPostingId)
                      else n.add(j.jobPostingId)
                      return n
                    })
                  }
                />
                {j.position} <span className="text-muted-foreground">· {j.company}</span>
              </label>
            ))}
          </div>
        </div>
      )}

      {error && (
        <div className="flex items-start gap-2 rounded-lg border border-border bg-accent p-3 text-sm text-accent-foreground">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
          {error}
        </div>
      )}
      <div className="flex flex-wrap gap-2">
        <Button variant="outline" onClick={() => submit('manual')} disabled={busy !== null}>
          {busy === 'manual' ? 'Creating…' : 'Create Manually'}
        </Button>
        <Button onClick={() => submit('ai')} disabled={busy !== null}>
          {busy === 'ai' ? 'Generating…' : 'Generate with AI'}
        </Button>
      </div>
      <p className="text-xs text-muted-foreground">Manual roadmaps make no AI call. AI generation is a paid request and runs only when you press the button.</p>
    </div>
  )
}

function RoadmapDetail({ id, onDeleted }: { id: number; onDeleted: () => void }) {
  const [roadmap, setRoadmap] = useState<Roadmap | null>(null)
  const [error, setError] = useState('')
  const [confirmRegen, setConfirmRegen] = useState(false)
  const [confirmDelete, setConfirmDelete] = useState(false)
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    roadmapsApi.get(id).then(setRoadmap).catch((e) => setError(errorMessage(e)))
  }, [id])

  const act = useCallback(async (fn: () => Promise<Roadmap>) => {
    setError('')
    try {
      setRoadmap(await fn())
    } catch (e) {
      setError(errorMessage(e))
    }
  }, [])

  if (!roadmap) return error ? <p className="text-sm text-destructive">{error}</p> : <LoadingState label="Loading roadmap…" />

  const isAi = roadmap.origin === 'AI'
  return (
    <div className="space-y-4">
      {error && <p className="text-sm text-destructive">{error}</p>}
      {roadmap.outdated && (
        <div className="flex items-start gap-3 rounded-lg border border-warning/30 bg-warning/10 p-4 text-warning">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
          <p className="text-sm">This roadmap is outdated — your target position or profile changed since it was generated. Your edits are kept either way.</p>
        </div>
      )}
      <div className="rounded-lg border border-border bg-card p-4">
        <div className="flex flex-wrap items-start justify-between gap-2">
          <div>
            <h3 className="text-base font-semibold text-foreground">{roadmap.title}</h3>
            <p className="text-sm text-muted-foreground">
              {roadmap.targetRole} · {roadmap.horizonMonths} months
              {roadmap.weeklyStudyHours ? ` · ${roadmap.weeklyStudyHours} h/week` : ''}
              {roadmap.startDate ? ` · starts ${roadmap.startDate}` : ''}
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            {roadmap.lifecycle !== 'ACTIVE' && (
              <Button size="sm" variant="outline" onClick={() => act(() => roadmapsApi.update(id, { lifecycle: 'ACTIVE' }))}>
                Reactivate
              </Button>
            )}
            {roadmap.lifecycle === 'ACTIVE' && (
              <Button size="sm" variant="outline" onClick={() => act(() => roadmapsApi.update(id, { lifecycle: 'COMPLETED' }))}>
                Mark completed
              </Button>
            )}
            {roadmap.lifecycle !== 'ARCHIVED' && (
              <Button size="sm" variant="outline" onClick={() => act(() => roadmapsApi.update(id, { lifecycle: 'ARCHIVED' }))}>
                Archive
              </Button>
            )}
            {isAi && (
              <Button size="sm" variant="outline" disabled={busy} onClick={() => setConfirmRegen(true)}>
                <RefreshCw className="h-4 w-4" />
                Re-generate
              </Button>
            )}
            <Button size="sm" variant="outline" aria-label="Delete roadmap" onClick={() => setConfirmDelete(true)}>
              <Trash2 className="h-4 w-4" />
            </Button>
          </div>
        </div>
        <ProgressBar value={roadmap.progressPercentage} done={roadmap.completedTaskCount} total={roadmap.totalTaskCount} />
        <p className="mt-1 text-xs text-muted-foreground">Progress is computed from your task states.</p>
        {roadmap.personalObjectives && <p className="mt-2 text-sm text-foreground">Objectives: {roadmap.personalObjectives}</p>}
        {roadmap.skillTargets.length > 0 && (
          <div className="mt-2 flex flex-wrap gap-1">
            {roadmap.skillTargets.map((t) => (
              <Badge key={t.id} variant="outline">
                {t.skillName}
                {t.desiredLevel != null && ` → ${t.desiredLevel}`}
              </Badge>
            ))}
          </div>
        )}
      </div>

      {roadmap.months.map((m) => (
        <MonthCard key={m.monthIndex} roadmapId={id} month={m} act={act} />
      ))}

      <p className="text-xs text-muted-foreground">{roadmap.disclaimer}</p>
      {isAi && (
        <p className="text-xs text-muted-foreground">
          Generated {new Date(roadmap.createdAt).toLocaleString()} with {roadmap.modelUsed} (prompt {roadmap.promptVersion})
        </p>
      )}

      <ConfirmDialog
        open={confirmRegen}
        onOpenChange={setConfirmRegen}
        title="Re-generate this roadmap?"
        description="Only untouched, pending AI tasks are replaced. Tasks you edited, added or completed — and your progress — are kept."
        confirmLabel="Re-generate"
        destructive={false}
        onConfirm={() => {
          setBusy(true)
          void act(() => roadmapsApi.regenerate(id)).finally(() => setBusy(false))
        }}
      />
      <ConfirmDialog
        open={confirmDelete}
        onOpenChange={setConfirmDelete}
        title="Delete this roadmap?"
        description="The roadmap and its progress will be permanently deleted. Consider archiving it instead."
        onConfirm={() => {
          roadmapsApi.remove(id).then(onDeleted).catch((e) => setError(errorMessage(e)))
        }}
      />
    </div>
  )
}

function MonthCard({ roadmapId, month, act }: { roadmapId: number; month: MonthlyPlan; act: (fn: () => Promise<Roadmap>) => Promise<void> }) {
  const [newTitle, setNewTitle] = useState('')
  const [newTopic, setNewTopic] = useState('')
  const topicOf = (t: PracticalTask) => month.topics.find((x) => x.id === t.topicId)?.title

  return (
    <div className="rounded-lg border border-border bg-card p-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h4 className="text-sm font-semibold text-foreground">
          Month {month.monthIndex}
          {month.objective ? `: ${month.objective}` : ''}
        </h4>
        <span className="text-xs text-muted-foreground">
          {month.completedTaskCount}/{month.totalTaskCount} done
        </span>
      </div>
      {month.skillGapRationale && <p className="mt-2 text-sm text-foreground">{month.skillGapRationale}</p>}
      {month.topics.length > 0 && (
        <div className="mt-2 flex flex-wrap gap-1">
          {month.topics.map((t) => (
            <Badge key={t.id} variant="outline" className="gap-1">
              {t.title}
              <button aria-label={`Remove topic ${t.title}`} onClick={() => act(() => roadmapsApi.deleteTopic(t.id))}>
                ×
              </button>
            </Badge>
          ))}
        </div>
      )}
      <div className="mt-3 space-y-1">
        {month.tasks.map((t) => (
          <TaskRow key={t.id} task={t} topicTitle={topicOf(t)} act={act} />
        ))}
        {month.tasks.length === 0 && <p className="text-sm text-muted-foreground">No tasks yet for this month.</p>}
      </div>
      <form
        className="mt-3 flex gap-2"
        onSubmit={(e) => {
          e.preventDefault()
          if (!newTitle.trim()) return
          const title = newTitle.trim()
          setNewTitle('')
          void act(() => roadmapsApi.addTask(roadmapId, { title, monthIndex: month.monthIndex }))
        }}
      >
        <Input aria-label={`New task for month ${month.monthIndex}`} placeholder="Add a task…" value={newTitle} onChange={(e) => setNewTitle(e.target.value)} />
        <Button type="submit" size="sm" variant="outline">
          Add task
        </Button>
      </form>
      <form
        className="mt-2 flex gap-2"
        onSubmit={(e) => {
          e.preventDefault()
          if (!newTopic.trim()) return
          const title = newTopic.trim()
          setNewTopic('')
          void act(() => roadmapsApi.addTopic(roadmapId, { monthIndex: month.monthIndex, title }))
        }}
      >
        <Input aria-label={`New topic for month ${month.monthIndex}`} placeholder="Add a topic…" value={newTopic} onChange={(e) => setNewTopic(e.target.value)} />
        <Button type="submit" size="sm" variant="outline">
          Add topic
        </Button>
      </form>
    </div>
  )
}

function TaskRow({
  task,
  topicTitle,
  act,
}: {
  task: PracticalTask
  topicTitle?: string
  act: (fn: () => Promise<Roadmap>) => Promise<void>
}) {
  const [editing, setEditing] = useState(false)
  const [title, setTitle] = useState(task.description)
  const [month, setMonth] = useState(String(task.monthIndex))
  const [week, setWeek] = useState(String(task.weekIndex ?? 1))
  const [priority, setPriority] = useState<TaskPriority>(task.priority)
  const [due, setDue] = useState(task.dueDate ?? '')
  const done = task.status === 'DONE'

  if (editing) {
    return (
      <div className="space-y-2 rounded-md border border-border p-2">
        <Input aria-label="Task title" value={title} onChange={(e) => setTitle(e.target.value)} />
        <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
          <Input aria-label="Month" type="number" min={1} value={month} onChange={(e) => setMonth(e.target.value)} />
          <Input aria-label="Week" type="number" min={1} max={5} value={week} onChange={(e) => setWeek(e.target.value)} />
          <select aria-label="Priority" className={selectClass} value={priority} onChange={(e) => setPriority(e.target.value as TaskPriority)}>
            <option value="LOW">Low</option>
            <option value="MEDIUM">Medium</option>
            <option value="HIGH">High</option>
          </select>
          <Input aria-label="Due date" type="date" value={due} onChange={(e) => setDue(e.target.value)} />
        </div>
        <div className="flex gap-2">
          <Button
            size="sm"
            onClick={() => {
              setEditing(false)
              void act(() =>
                roadmapsApi.updateTask(task.id, {
                  title: title.trim(),
                  monthIndex: Number(month),
                  weekIndex: Number(week),
                  priority,
                  ...(due ? { dueDate: due } : {}),
                }),
              )
            }}
          >
            Save
          </Button>
          <Button size="sm" variant="outline" onClick={() => setEditing(false)}>
            Cancel
          </Button>
        </div>
      </div>
    )
  }

  return (
    <div className="flex items-start gap-2 rounded-md px-2 py-1 text-sm hover:bg-secondary">
      <input
        type="checkbox"
        aria-label={`Complete ${task.description}`}
        className="mt-0.5 h-4 w-4 accent-primary"
        checked={done}
        onChange={() => act(() => roadmapsApi.updateTask(task.id, { status: done ? 'PENDING' : 'DONE' }))}
      />
      <span className={`flex-1 ${done ? 'text-muted-foreground line-through' : 'text-foreground'}`}>
        {task.description}
        <span className="text-xs text-muted-foreground">
          {topicTitle && ` · ${topicTitle}`}
          {task.relatedSkillName && ` · skill: ${task.relatedSkillName}`}
          {task.weekIndex && ` · week ${task.weekIndex}`}
          {task.dueDate && ` · due ${task.dueDate}`}
        </span>
      </span>
      <Badge variant={task.priority === 'HIGH' ? 'warning' : 'outline'}>{task.priority.toLowerCase()}</Badge>
      {task.userModified && <Badge variant="success">edited</Badge>}
      <button aria-label={`Edit ${task.description}`} onClick={() => setEditing(true)} className="text-muted-foreground hover:text-foreground">
        <Pencil className="h-3.5 w-3.5" />
      </button>
      <button aria-label={`Delete ${task.description}`} onClick={() => act(() => roadmapsApi.deleteTask(task.id))} className="text-muted-foreground hover:text-destructive">
        <Trash2 className="h-3.5 w-3.5" />
      </button>
    </div>
  )
}
