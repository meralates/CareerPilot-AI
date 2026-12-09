import { AlertTriangle, RefreshCw, Sparkles } from 'lucide-react'
import { useEffect, useState } from 'react'
import { jobAnalysisApi } from '@/api/jobAnalysis'
import type { JobAnalysis, RequirementItem, RequirementMatchStatus } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { EmptyState } from '@/components/ui/empty-state'
import { LoadingState } from '@/components/ui/spinner'
import { ApiError } from '@/lib/apiClient'

interface JobAnalysisSectionProps {
  jobId: number
}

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
  return 'Something went wrong while analyzing this job posting.'
}

function matchStatusVariant(status: RequirementMatchStatus): 'success' | 'warning' | 'destructive' | 'outline' {
  switch (status) {
    case 'MET':
      return 'success'
    case 'PARTIAL':
      return 'warning'
    case 'MISSING':
      return 'destructive'
    default:
      return 'outline'
  }
}

function eligibilityLabel(status: RequirementMatchStatus | null): string {
  if (status === null) return 'Not specified in posting'
  // A mandatory requirement in this category (e.g. a minimum years-of-experience bar) must read
  // unambiguously as "Not Met" here — the generic "MISSING" badge used for individual technical
  // requirement rows is too easy to miss as a hard eligibility gate.
  switch (status) {
    case 'MET':
      return 'Met'
    case 'PARTIAL':
      return 'Partially met'
    case 'MISSING':
      return 'Not Met'
    case 'UNVERIFIED':
      return 'Unverified'
    default:
      return status
  }
}

export function JobAnalysisSection({ jobId }: JobAnalysisSectionProps) {
  const [stage, setStage] = useState<Stage>('loading')
  const [analysis, setAnalysis] = useState<JobAnalysis | null>(null)
  const [errorMessage, setErrorMessage] = useState('')
  const [isAnalyzing, setIsAnalyzing] = useState(false)

  useEffect(() => {
    loadLatest()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [jobId])

  async function loadLatest() {
    setStage('loading')
    try {
      const latest = await jobAnalysisApi.getLatest(jobId)
      setAnalysis(latest)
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

  async function runAnalysis(force: boolean) {
    setIsAnalyzing(true)
    try {
      const result = await jobAnalysisApi.analyze(jobId, force)
      setAnalysis(result)
      setStage('loaded')
    } catch (err) {
      setErrorMessage(mapErrorToMessage(err))
      setStage('error')
    } finally {
      setIsAnalyzing(false)
    }
  }

  return (
    <div className="space-y-4">
      <div className="flex items-center justify-between">
        <h2 className="flex items-center gap-2 text-lg font-semibold text-foreground">
          <Sparkles className="h-5 w-5 text-primary" />
          AI Job Analysis
        </h2>
        {stage === 'loaded' && analysis && (
          <Button variant="outline" size="sm" onClick={() => runAnalysis(true)} disabled={isAnalyzing}>
            <RefreshCw className="h-4 w-4" />
            {isAnalyzing ? 'Re-analyzing…' : 'Re-analyze'}
          </Button>
        )}
      </div>

      {stage === 'loading' && <LoadingState label="Loading AI analysis…" />}

      {stage === 'empty' && (
        <EmptyState
          icon={Sparkles}
          title="No AI analysis yet"
          description="Run an AI analysis to compare this job posting against your Master CV and profile."
          action={
            <Button onClick={() => runAnalysis(false)} disabled={isAnalyzing}>
              {isAnalyzing ? 'Analyzing…' : 'Analyze with AI'}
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
          <Button onClick={() => runAnalysis(false)} disabled={isAnalyzing}>
            {isAnalyzing ? 'Analyzing…' : 'Try again'}
          </Button>
        </div>
      )}

      {stage === 'loaded' && analysis && <AnalysisResult analysis={analysis} />}
    </div>
  )
}

export function AnalysisResult({ analysis }: { analysis: JobAnalysis }) {
  const technicalRequirements = analysis.requirements.filter((r) =>
    ['SKILL', 'CERTIFICATION', 'SOFT_SKILL'].includes(r.category),
  )
  const mandatory = analysis.requirements.filter((r) => r.importance === 'MANDATORY')
  const matched = technicalRequirements.filter((r) => r.matchStatus === 'MET')
  const partiallyMatched = technicalRequirements.filter((r) => r.matchStatus === 'PARTIAL')
  const missing = technicalRequirements.filter((r) => r.matchStatus === 'MISSING')
  const unverified = analysis.requirements.filter((r) => r.matchStatus === 'UNVERIFIED')

  return (
    <div className="space-y-6">
      {analysis.outdated && (
        <div className="flex items-start gap-3 rounded-lg border border-warning/30 bg-warning/10 p-4 text-warning">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
          <p className="text-sm">
            This analysis is outdated — the job posting or your profile has changed since it ran. Re-analyze for
            up-to-date results.
          </p>
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2">
        <div className="rounded-lg border border-border bg-card p-4">
          <p className="text-xs font-medium uppercase text-muted-foreground">Technical Match Score</p>
          <p className="mt-1 text-3xl font-semibold text-foreground">
            {analysis.technicalScore !== null ? `${analysis.technicalScore}%` : '—'}
          </p>
          <p className="mt-1 text-xs text-muted-foreground">{analysis.disclaimer}</p>
        </div>
        <div className="rounded-lg border border-border bg-card p-4">
          <p className="text-xs font-medium uppercase text-muted-foreground">Coverage Rate</p>
          <p className="mt-1 text-3xl font-semibold text-foreground">
            {analysis.coverageRate !== null ? `${analysis.coverageRate}%` : '—'}
          </p>
          <p className="mt-1 text-xs text-muted-foreground">Share of technical requirements with enough evidence to judge.</p>
        </div>
      </div>

      <div className="grid gap-3 sm:grid-cols-3">
        <EligibilityCard label="Experience" status={analysis.experienceEligibility} />
        <EligibilityCard label="Education" status={analysis.educationEligibility} />
        <EligibilityCard label="Language" status={analysis.languageEligibility} />
      </div>

      <RequirementSection title="Mandatory Requirements" items={mandatory} emptyText="No mandatory requirements were found in this posting." />
      <RequirementSection title="Matched Skills" items={matched} emptyText="No matched technical requirements yet." />
      <RequirementSection title="Partially Matched Skills" items={partiallyMatched} emptyText="No partially matched technical requirements." />
      <RequirementSection title="Missing Skills" items={missing} emptyText="No missing technical requirements." />
      <RequirementSection
        title="Unverified Requirements"
        items={unverified}
        emptyText="Nothing is unverified — every requirement had enough evidence to judge."
      />

      <p className="text-xs text-muted-foreground">
        Analyzed {new Date(analysis.createdAt).toLocaleString()} with {analysis.modelUsed} (prompt {analysis.promptVersion})
      </p>
    </div>
  )
}

function EligibilityCard({ label, status }: { label: string; status: RequirementMatchStatus | null }) {
  return (
    <div className="rounded-lg border border-border bg-card p-3">
      <p className="text-xs font-medium uppercase text-muted-foreground">{label} eligibility</p>
      {status === null ? (
        <p className="mt-1 text-sm text-muted-foreground">{eligibilityLabel(status)}</p>
      ) : (
        <Badge variant={matchStatusVariant(status)} className="mt-1">
          {eligibilityLabel(status)}
        </Badge>
      )}
    </div>
  )
}

function RequirementSection({
  title,
  items,
  emptyText,
}: {
  title: string
  items: RequirementItem[]
  emptyText: string
}) {
  return (
    <div className="space-y-2">
      <h3 className="text-sm font-semibold text-foreground">
        {title} <span className="text-muted-foreground">({items.length})</span>
      </h3>
      {items.length === 0 ? (
        <p className="text-sm text-muted-foreground">{emptyText}</p>
      ) : (
        <div className="space-y-2">
          {items.map((item) => (
            <RequirementRow key={item.id} item={item} />
          ))}
        </div>
      )}
    </div>
  )
}

function RequirementRow({ item }: { item: RequirementItem }) {
  return (
    <div className="rounded-lg border border-border bg-card p-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <span className="text-sm font-medium text-foreground">{item.name}</span>
          <Badge variant="outline">{item.category.replace('_', ' ')}</Badge>
          {item.importance === 'MANDATORY' && <Badge variant="outline">Mandatory</Badge>}
        </div>
        <Badge variant={matchStatusVariant(item.matchStatus)}>{item.matchStatus}</Badge>
      </div>
      <p className="mt-1 text-sm text-muted-foreground">{item.description}</p>
      {item.minimumLevel && (
        <p className="mt-1 text-xs text-muted-foreground">Minimum: {item.minimumLevel}</p>
      )}
      {item.sourceEvidence && (
        <p className="mt-1 text-xs text-muted-foreground">
          <span className="font-medium">Job posting: </span>"{item.sourceEvidence}"
        </p>
      )}
      {item.userEvidence && (
        <p className="mt-1 text-xs text-muted-foreground">
          <span className="font-medium">Your profile: </span>"{item.userEvidence}"
        </p>
      )}
    </div>
  )
}
