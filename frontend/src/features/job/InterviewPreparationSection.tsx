import { AlertTriangle, GraduationCap, RefreshCw } from 'lucide-react'
import { useEffect, useState } from 'react'
import { interviewPreparationApi } from '@/api/interviewPreparation'
import type { InterviewPreparation, Priority, StudyTopic } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { EmptyState } from '@/components/ui/empty-state'
import { LoadingState } from '@/components/ui/spinner'
import { ApiError } from '@/lib/apiClient'

interface InterviewPreparationSectionProps {
  jobId: number
}

type Stage = 'loading' | 'empty' | 'error' | 'loaded'

const PRIORITY_RANK: Record<Priority, number> = { HIGH: 0, MEDIUM: 1, LOW: 2 }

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
  return 'Something went wrong while preparing this interview guide.'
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

export function InterviewPreparationSection({ jobId }: InterviewPreparationSectionProps) {
  const [stage, setStage] = useState<Stage>('loading')
  const [preparation, setPreparation] = useState<InterviewPreparation | null>(null)
  const [errorMessage, setErrorMessage] = useState('')
  const [isRunning, setIsRunning] = useState(false)

  useEffect(() => {
    loadLatest()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [jobId])

  async function loadLatest() {
    setStage('loading')
    try {
      const latest = await interviewPreparationApi.getLatest(jobId)
      setPreparation(latest)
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

  async function runPreparation(force: boolean) {
    setIsRunning(true)
    try {
      const result = await interviewPreparationApi.analyze(jobId, force)
      setPreparation(result)
      setStage('loaded')
    } catch (err) {
      setErrorMessage(mapErrorToMessage(err))
      setStage('error')
    } finally {
      setIsRunning(false)
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <h2 className="flex items-center gap-2 text-lg font-semibold text-foreground">
          <GraduationCap className="h-5 w-5 text-primary" />
          Interview Preparation
        </h2>
        {stage === 'loaded' && preparation && (
          <Button variant="outline" size="sm" onClick={() => runPreparation(true)} disabled={isRunning}>
            <RefreshCw className="h-4 w-4" />
            {isRunning ? 'Re-generating…' : 'Re-generate'}
          </Button>
        )}
      </div>

      {stage === 'loading' && <LoadingState label="Loading interview preparation…" />}

      {stage === 'empty' && (
        <EmptyState
          icon={GraduationCap}
          title="No interview preparation yet"
          description="Generate a personalized, topic-based study guide from this job posting and your verified profile."
          action={
            <Button onClick={() => runPreparation(false)} disabled={isRunning}>
              {isRunning ? 'Preparing…' : 'Generate Interview Preparation'}
            </Button>
          }
        />
      )}

      {stage === 'error' && (
        <div className="space-y-4">
          <div className="flex items-start gap-3 rounded-lg border border-border bg-accent p-4 text-accent-foreground">
            <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
            <p className="text-sm">{errorMessage}</p>
          </div>
          <Button onClick={() => runPreparation(false)} disabled={isRunning}>
            {isRunning ? 'Preparing…' : 'Try again'}
          </Button>
        </div>
      )}

      {stage === 'loaded' && preparation && <PreparationResult preparation={preparation} />}
    </div>
  )
}

function PreparationResult({ preparation }: { preparation: InterviewPreparation }) {
  const sorted = [...preparation.topics].sort((a, b) => PRIORITY_RANK[a.priority] - PRIORITY_RANK[b.priority])

  return (
    <div className="space-y-4">
      {preparation.outdated && (
        <div className="flex items-start gap-3 rounded-lg border border-warning/30 bg-warning/10 p-4 text-warning">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
          <p className="text-sm">
            This preparation guide is outdated — the job posting or your profile has changed since it ran.
            Re-generate for up-to-date topics.
          </p>
        </div>
      )}

      {sorted.length === 0 ? (
        <p className="text-sm text-muted-foreground">No study topics were generated for this posting.</p>
      ) : (
        <div className="space-y-3">
          {sorted.map((topic, index) => (
            <StudyTopicCard key={index} topic={topic} />
          ))}
        </div>
      )}

      <p className="text-xs text-muted-foreground">{preparation.disclaimer}</p>
      <p className="text-xs text-muted-foreground">
        Generated {new Date(preparation.createdAt).toLocaleString()} with {preparation.modelUsed} (prompt{' '}
        {preparation.promptVersion})
      </p>
    </div>
  )
}

function StudyTopicCard({ topic }: { topic: StudyTopic }) {
  return (
    <div className="rounded-lg border border-border bg-card p-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <span className="text-sm font-semibold text-foreground">{topic.topic}</span>
        <Badge variant={priorityVariant(topic.priority)}>{topic.priority}</Badge>
      </div>
      <p className="mt-1 text-sm text-muted-foreground">{topic.reason}</p>

      {topic.subtopics.length > 0 && (
        <div className="mt-2 flex flex-wrap gap-1">
          {topic.subtopics.map((subtopic, i) => (
            <Badge key={i} variant="outline">
              {subtopic}
            </Badge>
          ))}
        </div>
      )}

      {topic.keyPoints.length > 0 && (
        <ul className="mt-2 list-disc space-y-0.5 pl-5 text-sm text-foreground">
          {topic.keyPoints.map((point, i) => (
            <li key={i}>{point}</li>
          ))}
        </ul>
      )}

      {topic.relevantProjects.length > 0 && (
        <p className="mt-2 text-xs text-muted-foreground">
          <span className="font-medium">Projects to mention: </span>
          {topic.relevantProjects.join(', ')}
        </p>
      )}

      {topic.skillGap && (
        <p className="mt-2 text-xs text-warning">
          <span className="font-medium">Gap: </span>
          {topic.skillGap}
        </p>
      )}
    </div>
  )
}
