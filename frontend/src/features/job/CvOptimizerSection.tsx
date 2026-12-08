import { AlertTriangle, RefreshCw, Sparkles, Upload } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { cvOptimizationApi } from '@/api/cvOptimization'
import { resumeApi } from '@/api/resume'
import type { CvOptimization, Priority, Recommendation, RecommendationCategory, Resume } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { EmptyState } from '@/components/ui/empty-state'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { LoadingState } from '@/components/ui/spinner'
import { useToast } from '@/components/ui/toast'
import { ApiError } from '@/lib/apiClient'

interface CvOptimizerSectionProps {
  jobId: number
}

type Stage = 'loading' | 'empty' | 'error' | 'loaded'

const PRIORITY_RANK: Record<Priority, number> = { HIGH: 0, MEDIUM: 1, LOW: 2 }

const CATEGORY_LABELS: Record<RecommendationCategory, string> = {
  MISSING_WEAK_EMPHASIS: 'Missing/weak emphasis',
  SKILL_TO_HIGHLIGHT: 'Skill to highlight',
  PROJECT_TO_HIGHLIGHT: 'Project to highlight',
  UNNECESSARY_CONTENT: 'Unnecessary content',
  WORDING_IMPROVEMENT: 'Wording improvement',
}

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
  return 'Something went wrong while optimizing this CV.'
}

function priorityVariant(priority: Priority): 'destructive' | 'warning' | 'outline' {
  switch (priority) {
    case 'HIGH':
      return 'destructive'
    case 'MEDIUM':
      return 'warning'
    default:
      return 'outline'
  }
}

export function CvOptimizerSection({ jobId }: CvOptimizerSectionProps) {
  const { showSuccess, showError } = useToast()
  const fileInputRef = useRef<HTMLInputElement>(null)
  const [resumes, setResumes] = useState<Resume[]>([])
  const [resumesLoaded, setResumesLoaded] = useState(false)
  const [selectedResumeId, setSelectedResumeId] = useState<number | null>(null)
  const [stage, setStage] = useState<Stage>('loading')
  const [optimization, setOptimization] = useState<CvOptimization | null>(null)
  const [errorMessage, setErrorMessage] = useState('')
  const [isRunning, setIsRunning] = useState(false)
  const [isUploading, setIsUploading] = useState(false)

  useEffect(() => {
    resumeApi
      .list()
      .then((all) => {
        const applicationResumes = all.filter((r) => r.type === 'APPLICATION')
        setResumes(applicationResumes)
        if (applicationResumes.length > 0) {
          setSelectedResumeId((current) => current ?? applicationResumes[0].id)
        }
      })
      .finally(() => setResumesLoaded(true))
  }, [])

  useEffect(() => {
    if (selectedResumeId !== null) {
      loadLatest(selectedResumeId)
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selectedResumeId, jobId])

  async function loadLatest(resumeId: number) {
    setStage('loading')
    try {
      const latest = await cvOptimizationApi.getLatest(jobId, resumeId)
      setOptimization(latest)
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

  async function runOptimization(force: boolean) {
    if (selectedResumeId === null) return
    setIsRunning(true)
    try {
      const result = await cvOptimizationApi.analyze(jobId, selectedResumeId, force)
      setOptimization(result)
      setStage('loaded')
    } catch (err) {
      setErrorMessage(mapErrorToMessage(err))
      setStage('error')
    } finally {
      setIsRunning(false)
    }
  }

  async function handleFileSelected(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) return
    setIsUploading(true)
    try {
      const resume = await resumeApi.upload('APPLICATION', file)
      setResumes((current) => [resume, ...current])
      setSelectedResumeId(resume.id)
      if (resume.textExtracted) {
        showSuccess('Application CV uploaded.')
      } else {
        showError(
          'File uploaded, but text could not be read automatically. Add it manually from the Resumes tab in your profile before optimizing.',
        )
      }
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not upload this file.')
    } finally {
      setIsUploading(false)
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="flex items-center gap-2 text-lg font-semibold text-foreground">
          <Sparkles className="h-5 w-5 text-primary" />
          AI CV Optimizer
        </h2>
        {stage === 'loaded' && optimization && selectedResumeId !== null && (
          <Button variant="outline" size="sm" onClick={() => runOptimization(true)} disabled={isRunning}>
            <RefreshCw className="h-4 w-4" />
            {isRunning ? 'Re-analyzing…' : 'Re-analyze'}
          </Button>
        )}
      </div>

      {resumesLoaded && resumes.length > 0 && (
        <div className="flex flex-wrap items-center gap-2">
          <Select
            value={selectedResumeId !== null ? String(selectedResumeId) : undefined}
            onValueChange={(value) => setSelectedResumeId(Number(value))}
          >
            <SelectTrigger className="w-72">
              <SelectValue placeholder="Select an Application CV" />
            </SelectTrigger>
            <SelectContent>
              {resumes.map((resume) => (
                <SelectItem key={resume.id} value={String(resume.id)}>
                  Application CV v{resume.version} — {resume.sourceFileName ?? 'Manual entry'}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
          <input ref={fileInputRef} type="file" accept="application/pdf" className="hidden" onChange={handleFileSelected} />
          <Button variant="outline" size="sm" onClick={() => fileInputRef.current?.click()} disabled={isUploading}>
            <Upload className="h-4 w-4" />
            {isUploading ? 'Uploading…' : 'Upload a different CV'}
          </Button>
        </div>
      )}

      {resumesLoaded && resumes.length === 0 && (
        <EmptyState
          icon={Upload}
          title="No Application CV yet"
          description="Upload the exact CV you plan to submit for this job."
          action={
            <>
              <input ref={fileInputRef} type="file" accept="application/pdf" className="hidden" onChange={handleFileSelected} />
              <Button onClick={() => fileInputRef.current?.click()} disabled={isUploading}>
                <Upload className="h-4 w-4" />
                {isUploading ? 'Uploading…' : 'Upload Application CV'}
              </Button>
            </>
          }
        />
      )}

      {selectedResumeId !== null && stage === 'loading' && <LoadingState label="Loading CV optimization…" />}

      {selectedResumeId !== null && stage === 'empty' && (
        <EmptyState
          icon={Sparkles}
          title="No CV optimization yet"
          description="Run the AI optimizer to compare this Application CV against the job posting and your verified profile."
          action={
            <Button onClick={() => runOptimization(false)} disabled={isRunning}>
              {isRunning ? 'Analyzing…' : 'Generate CV Recommendations'}
            </Button>
          }
        />
      )}

      {selectedResumeId !== null && stage === 'error' && (
        <div className="space-y-4">
          <div className="flex items-start gap-3 rounded-lg border border-border bg-accent p-4 text-accent-foreground">
            <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
            <p className="text-sm">{errorMessage}</p>
          </div>
          <Button onClick={() => runOptimization(false)} disabled={isRunning}>
            {isRunning ? 'Analyzing…' : 'Try again'}
          </Button>
        </div>
      )}

      {selectedResumeId !== null && stage === 'loaded' && optimization && <OptimizationResult optimization={optimization} />}
    </div>
  )
}

function OptimizationResult({ optimization }: { optimization: CvOptimization }) {
  const sorted = [...optimization.recommendations].sort(
    (a, b) => PRIORITY_RANK[a.priority] - PRIORITY_RANK[b.priority],
  )

  return (
    <div className="space-y-4">
      {optimization.outdated && (
        <div className="flex items-start gap-3 rounded-lg border border-warning/30 bg-warning/10 p-4 text-warning">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
          <p className="text-sm">
            This optimization is outdated — the job posting, this CV, or your profile has changed since it ran.
            Re-analyze for up-to-date suggestions.
          </p>
        </div>
      )}

      {sorted.length === 0 ? (
        <p className="text-sm text-muted-foreground">
          No suggestions — nothing stood out as a grounded improvement for this posting.
        </p>
      ) : (
        <div className="space-y-2">
          {sorted.map((recommendation, index) => (
            <RecommendationCard key={index} recommendation={recommendation} />
          ))}
        </div>
      )}

      <p className="text-xs text-muted-foreground">{optimization.disclaimer}</p>
      <p className="text-xs text-muted-foreground">
        Analyzed {new Date(optimization.createdAt).toLocaleString()} with {optimization.modelUsed} (prompt{' '}
        {optimization.promptVersion})
      </p>
    </div>
  )
}

function RecommendationCard({ recommendation }: { recommendation: Recommendation }) {
  return (
    <div className="rounded-lg border border-border bg-card p-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <span className="text-sm font-medium text-foreground">{recommendation.title}</span>
          <Badge variant="outline">{CATEGORY_LABELS[recommendation.category]}</Badge>
        </div>
        <Badge variant={priorityVariant(recommendation.priority)}>{recommendation.priority}</Badge>
      </div>
      <p className="mt-1 text-sm text-muted-foreground">{recommendation.rationale}</p>
      {recommendation.currentPhrasing && (
        <p className="mt-1 text-xs text-muted-foreground">
          <span className="font-medium">Current: </span>"{recommendation.currentPhrasing}"
        </p>
      )}
      {recommendation.suggestedPhrasing && (
        <p className="mt-1 text-xs text-foreground">
          <span className="font-medium">Suggested: </span>"{recommendation.suggestedPhrasing}"
        </p>
      )}
      {recommendation.evidence && (
        <p className="mt-1 text-xs text-muted-foreground">
          <span className="font-medium">Your profile: </span>"{recommendation.evidence}"
        </p>
      )}
    </div>
  )
}
