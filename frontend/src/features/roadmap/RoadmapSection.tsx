import { AlertTriangle, ChevronDown, ChevronUp, Compass, RefreshCw } from 'lucide-react'
import { useEffect, useState } from 'react'
import { bulkJobAnalysisApi } from '@/api/bulkJobAnalysis'
import { roadmapApi } from '@/api/roadmap'
import type { JobPostingAnalysisStatus, MonthlyPlan, PracticalTask, Roadmap } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { EmptyState } from '@/components/ui/empty-state'
import { LoadingState } from '@/components/ui/spinner'
import { ApiError } from '@/lib/apiClient'

type Stage = 'loading' | 'empty' | 'error' | 'loaded'

function mapErrorToMessage(err: unknown): string {
  if (err instanceof ApiError) {
    if (err.status === 400) {
      return err.message
    }
    if (err.status === 503) {
      return 'AI is not configured yet. Set OPENROUTER_API_KEY and OPENROUTER_MODEL on the backend to enable this feature.'
    }
    if (err.status === 429) {
      return 'Too many AI requests right now. Please wait a moment and try again.'
    }
    if (err.status === 504) {
      return 'The AI request timed out. Please try again.'
    }
    if (err.status === 502) {
      return 'The AI response could not be processed. Please try again.'
    }
    return err.message
  }
  return 'Something went wrong while generating the roadmap.'
}

export function RoadmapSection() {
  const [stage, setStage] = useState<Stage>('loading')
  const [roadmap, setRoadmap] = useState<Roadmap | null>(null)
  const [errorMessage, setErrorMessage] = useState('')
  const [isGenerating, setIsGenerating] = useState(false)
  const [showJobPicker, setShowJobPicker] = useState(false)
  const [candidates, setCandidates] = useState<JobPostingAnalysisStatus[]>([])
  const [selectedIds, setSelectedIds] = useState<Set<number>>(new Set())

  useEffect(() => {
    loadLatest()
  }, [])

  useEffect(() => {
    if (showJobPicker && candidates.length === 0) {
      bulkJobAnalysisApi.candidates().then(setCandidates).catch(() => undefined)
    }
  }, [showJobPicker, candidates.length])

  async function loadLatest() {
    setStage('loading')
    try {
      const latest = await roadmapApi.getLatest()
      setRoadmap(latest)
      setStage('loaded')
    } catch (err) {
      if (err instanceof ApiError && err.status === 404) {
        setStage('empty')
      } else {
        setErrorMessage(mapErrorToMessage(err))
        setStage('error')
      }
    }
  }

  async function generate(force: boolean) {
    setIsGenerating(true)
    try {
      const result = await roadmapApi.generate([...selectedIds], force)
      setRoadmap(result)
      setStage('loaded')
    } catch (err) {
      setErrorMessage(mapErrorToMessage(err))
      setStage('error')
    } finally {
      setIsGenerating(false)
    }
  }

  async function toggleTask(task: PracticalTask) {
    const nextStatus = task.status === 'DONE' ? 'PENDING' : 'DONE'
    const updated = await roadmapApi.updateTaskStatus(task.id, nextStatus)
    setRoadmap(updated)
  }

  function toggleCandidate(id: number) {
    setSelectedIds((current) => {
      const next = new Set(current)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
  }

  const jobPicker = (
    <div className="space-y-2">
      <button
        type="button"
        onClick={() => setShowJobPicker((v) => !v)}
        className="flex items-center gap-1 text-sm text-primary hover:underline"
      >
        {showJobPicker ? <ChevronUp className="h-4 w-4" /> : <ChevronDown className="h-4 w-4" />}
        Include job postings from Bulk Analysis (optional)
      </button>
      {showJobPicker && (
        <div className="max-h-48 space-y-1 overflow-y-auto rounded-lg border border-border bg-card p-2">
          {candidates.length === 0 ? (
            <p className="px-2 py-1 text-sm text-muted-foreground">No job postings yet.</p>
          ) : (
            candidates.map((candidate) => (
              <label key={candidate.jobPostingId} className="flex items-center gap-2 rounded-md px-2 py-1 text-sm hover:bg-secondary">
                <input
                  type="checkbox"
                  className="h-4 w-4 accent-primary"
                  checked={selectedIds.has(candidate.jobPostingId)}
                  onChange={() => toggleCandidate(candidate.jobPostingId)}
                />
                <span className="text-foreground">
                  {candidate.position} <span className="text-muted-foreground">· {candidate.company}</span>
                </span>
                {!candidate.hasAnalysis && <Badge variant="outline">Not analyzed</Badge>}
              </label>
            ))
          )}
        </div>
      )}
    </div>
  )

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <h2 className="flex items-center gap-2 text-lg font-semibold text-foreground">
          <Compass className="h-5 w-5 text-primary" />
          AI Career Roadmap
        </h2>
        {stage === 'loaded' && roadmap && (
          <Button variant="outline" size="sm" onClick={() => generate(true)} disabled={isGenerating}>
            <RefreshCw className="h-4 w-4" />
            {isGenerating ? 'Re-generating…' : 'Re-generate'}
          </Button>
        )}
      </div>

      {stage === 'loading' && <LoadingState label="Loading career roadmap…" />}

      {stage === 'empty' && (
        <div className="space-y-4">
          {jobPicker}
          <EmptyState
            icon={Compass}
            title="No career roadmap yet"
            description="Generate a personalized 6-month development plan from your target position, verified profile, and portfolio."
            action={
              <Button onClick={() => generate(false)} disabled={isGenerating}>
                {isGenerating ? 'Generating…' : 'Generate Career Roadmap'}
              </Button>
            }
          />
        </div>
      )}

      {stage === 'error' && (
        <div className="space-y-4">
          {jobPicker}
          <div className="flex items-start gap-3 rounded-lg border border-border bg-accent p-4 text-accent-foreground">
            <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
            <p className="text-sm">{errorMessage}</p>
          </div>
          <Button onClick={() => generate(false)} disabled={isGenerating}>
            {isGenerating ? 'Generating…' : 'Try again'}
          </Button>
        </div>
      )}

      {stage === 'loaded' && roadmap && <RoadmapResult roadmap={roadmap} onToggleTask={toggleTask} />}
    </div>
  )
}

function RoadmapResult({ roadmap, onToggleTask }: { roadmap: Roadmap; onToggleTask: (task: PracticalTask) => void }) {
  return (
    <div className="space-y-4">
      {roadmap.outdated && (
        <div className="flex items-start gap-3 rounded-lg border border-warning/30 bg-warning/10 p-4 text-warning">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
          <p className="text-sm">
            This roadmap is outdated — your target position, profile, or selected job postings have changed since it
            was generated. Re-generate for an up-to-date plan.
          </p>
        </div>
      )}

      <div className="rounded-lg border border-border bg-card p-4">
        <div className="flex items-center justify-between">
          <p className="text-sm font-medium text-foreground">Overall progress</p>
          <p className="text-sm text-muted-foreground">
            {roadmap.completedTaskCount}/{roadmap.totalTaskCount} tasks
          </p>
        </div>
        <div className="mt-2 h-2 w-full rounded-full bg-secondary">
          <div
            className="h-2 rounded-full bg-primary"
            style={{ width: `${roadmap.progressPercentage ?? 0}%` }}
          />
        </div>
      </div>

      <div className="space-y-4">
        {roadmap.months.map((month) => (
          <MonthCard key={month.monthIndex} month={month} onToggleTask={onToggleTask} />
        ))}
      </div>

      <p className="text-xs text-muted-foreground">{roadmap.disclaimer}</p>
      <p className="text-xs text-muted-foreground">
        Generated {new Date(roadmap.createdAt).toLocaleString()} with {roadmap.modelUsed} (prompt{' '}
        {roadmap.promptVersion})
      </p>
    </div>
  )
}

function MonthCard({ month, onToggleTask }: { month: MonthlyPlan; onToggleTask: (task: PracticalTask) => void }) {
  return (
    <div className="rounded-lg border border-border bg-card p-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="text-sm font-semibold text-foreground">Month {month.monthIndex}: {month.objective}</h3>
        <span className="text-xs text-muted-foreground">
          {month.completedTaskCount}/{month.totalTaskCount} done
        </span>
      </div>

      {month.prioritySkills.length > 0 && (
        <div className="mt-2 flex flex-wrap gap-1">
          {month.prioritySkills.map((skill, i) => (
            <Badge key={i} variant="outline">
              {skill}
            </Badge>
          ))}
        </div>
      )}

      {month.technicalSubtopics.length > 0 && (
        <p className="mt-2 text-sm text-muted-foreground">Subtopics: {month.technicalSubtopics.join(', ')}</p>
      )}

      {month.skillGapRationale && <p className="mt-2 text-sm text-foreground">{month.skillGapRationale}</p>}

      {month.tasks.length > 0 && (
        <div className="mt-3 space-y-1">
          <p className="text-xs font-medium uppercase text-muted-foreground">Practical tasks</p>
          {month.tasks.map((task) => (
            <label key={task.id} className="flex items-start gap-2 rounded-md px-2 py-1 text-sm hover:bg-secondary">
              <input
                type="checkbox"
                className="mt-0.5 h-4 w-4 accent-primary"
                checked={task.status === 'DONE'}
                onChange={() => onToggleTask(task)}
              />
              <span className={task.status === 'DONE' ? 'text-muted-foreground line-through' : 'text-foreground'}>
                {task.description}
                {task.relatedSkillName && <span className="text-xs text-muted-foreground"> · skill: {task.relatedSkillName}</span>}
                {task.relatedProjectName && <span className="text-xs text-muted-foreground"> · project: {task.relatedProjectName}</span>}
              </span>
            </label>
          ))}
        </div>
      )}

      {month.suggestedPortfolioProjects.length > 0 && (
        <p className="mt-2 text-xs text-muted-foreground">
          <span className="font-medium">Project ideas: </span>
          {month.suggestedPortfolioProjects.join(', ')}
        </p>
      )}

      {month.completionCriteria.length > 0 && (
        <p className="mt-1 text-xs text-muted-foreground">
          <span className="font-medium">Done when: </span>
          {month.completionCriteria.join('; ')}
        </p>
      )}
    </div>
  )
}
