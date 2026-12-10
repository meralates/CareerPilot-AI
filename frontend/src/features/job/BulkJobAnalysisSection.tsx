import { AlertTriangle, BarChart3 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { bulkJobAnalysisApi } from '@/api/bulkJobAnalysis'
import type { BulkJobAnalysisResult, JobPostingAnalysisStatus, TechnologyFrequency } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { EmptyState } from '@/components/ui/empty-state'
import { Input } from '@/components/ui/input'
import { LoadingState } from '@/components/ui/spinner'
import { ApiError } from '@/lib/apiClient'

function mapErrorToMessage(err: unknown): string {
  if (err instanceof ApiError) {
    return err.message
  }
  return 'Something went wrong while running the bulk analysis.'
}

function Bar({ label, value, total }: { label: string; value: number; total: number }) {
  const pct = total === 0 ? 0 : Math.round((value / total) * 100)
  return (
    <div className="space-y-1">
      <div className="flex items-center justify-between text-xs text-muted-foreground">
        <span>{label}</span>
        <span>
          {value} ({pct}%)
        </span>
      </div>
      <div className="h-2 w-full rounded-full bg-secondary">
        <div className="h-2 rounded-full bg-primary" style={{ width: `${pct}%` }} />
      </div>
    </div>
  )
}

export function BulkJobAnalysisSection() {
  const [candidates, setCandidates] = useState<JobPostingAnalysisStatus[]>([])
  const [candidatesLoading, setCandidatesLoading] = useState(true)
  const [search, setSearch] = useState('')
  const [seniority, setSeniority] = useState('')
  const [selectedIds, setSelectedIds] = useState<Set<number>>(new Set())
  const [result, setResult] = useState<BulkJobAnalysisResult | null>(null)
  const [isAnalyzing, setIsAnalyzing] = useState(false)
  const [errorMessage, setErrorMessage] = useState('')

  useEffect(() => {
    setCandidatesLoading(true)
    const timeout = setTimeout(() => {
      bulkJobAnalysisApi
        .candidates(search || undefined, seniority || undefined)
        .then(setCandidates)
        .catch((err) => setErrorMessage(mapErrorToMessage(err)))
        .finally(() => setCandidatesLoading(false))
    }, 250)
    return () => clearTimeout(timeout)
  }, [search, seniority])

  function toggle(id: number) {
    setSelectedIds((current) => {
      const next = new Set(current)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
  }

  async function runAnalysis() {
    setIsAnalyzing(true)
    setErrorMessage('')
    try {
      const response = await bulkJobAnalysisApi.analyze([...selectedIds])
      setResult(response)
    } catch (err) {
      setErrorMessage(mapErrorToMessage(err))
    } finally {
      setIsAnalyzing(false)
    }
  }

  return (
    <div className="space-y-4 border-t border-border pt-6">
      <div>
        <h2 className="flex items-center gap-2 text-lg font-semibold text-foreground">
          <BarChart3 className="h-5 w-5 text-primary" />
          Bulk Job Analysis
        </h2>
        <p className="text-sm text-muted-foreground">
          Select job postings below to see technology demand, your match distribution, and skill gaps across all of
          them. This reuses your existing AI Job Analysis results — it never runs a new AI analysis by itself.
        </p>
      </div>

      <div className="flex flex-wrap gap-2">
        <Input
          placeholder="Filter by company or position…"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          className="max-w-xs"
        />
        <Input
          placeholder="Filter by seniority…"
          value={seniority}
          onChange={(e) => setSeniority(e.target.value)}
          className="max-w-xs"
        />
      </div>

      {candidatesLoading ? (
        <LoadingState label="Loading job postings…" />
      ) : candidates.length === 0 ? (
        <EmptyState icon={BarChart3} title="No job postings match these filters" />
      ) : (
        <div className="max-h-64 space-y-1 overflow-y-auto rounded-lg border border-border bg-card p-2">
          {candidates.map((candidate) => (
            <label
              key={candidate.jobPostingId}
              className="flex items-center gap-3 rounded-md px-2 py-1.5 text-sm hover:bg-secondary"
            >
              <input
                type="checkbox"
                className="h-4 w-4 accent-primary"
                checked={selectedIds.has(candidate.jobPostingId)}
                onChange={() => toggle(candidate.jobPostingId)}
              />
              <span className="flex-1 text-foreground">
                {candidate.position} <span className="text-muted-foreground">· {candidate.company}</span>
                {candidate.seniority && <span className="text-muted-foreground"> · {candidate.seniority}</span>}
              </span>
              {!candidate.hasAnalysis && <Badge variant="outline">Not analyzed</Badge>}
              {candidate.hasAnalysis && candidate.outdated && <Badge variant="warning">Needs re-analysis</Badge>}
              {candidate.saved === false && <Badge variant="outline">Not saved</Badge>}
            </label>
          ))}
        </div>
      )}

      <Button onClick={runAnalysis} disabled={selectedIds.size === 0 || isAnalyzing}>
        {isAnalyzing ? 'Analyzing…' : `Analyze ${selectedIds.size} selected`}
      </Button>

      {errorMessage && (
        <div className="flex items-start gap-3 rounded-lg border border-border bg-accent p-4 text-accent-foreground">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
          <p className="text-sm">{errorMessage}</p>
        </div>
      )}

      {result && <BulkResult result={result} />}
    </div>
  )
}

function BulkResult({ result }: { result: BulkJobAnalysisResult }) {
  const importanceTotal = result.importanceDistribution.mandatory + result.importanceDistribution.preferred + result.importanceDistribution.unspecified
  const matchTotal =
    result.matchDistribution.met + result.matchDistribution.partial + result.matchDistribution.missing + result.matchDistribution.unverified

  return (
    <div className="space-y-6">
      <div className="grid gap-3 sm:grid-cols-4">
        <StatCard label="Selected" value={result.selectedCount} />
        <StatCard label="Analyzed" value={result.analyzedCount} />
        <StatCard label="Not analyzed" value={result.notAnalyzedCount} />
        <StatCard label="Coverage" value={result.coverageRate !== null ? `${result.coverageRate}%` : '—'} />
      </div>

      {result.outdatedCount > 0 && (
        <div className="flex items-start gap-3 rounded-lg border border-warning/30 bg-warning/10 p-4 text-warning">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
          <p className="text-sm">
            {result.outdatedCount} of the analyzed postings need re-analysis (the posting or your profile changed since
            they were last analyzed) — the numbers below still include them.
          </p>
        </div>
      )}

      {result.notAnalyzedJobPostings.length > 0 && (
        <div className="space-y-1">
          <h3 className="text-sm font-semibold text-foreground">Not analyzed yet</h3>
          <p className="text-sm text-muted-foreground">
            {result.notAnalyzedJobPostings.map((p) => `${p.position} at ${p.company}`).join(', ')} — open each job
            posting and run "Analyze with AI" to include it here.
          </p>
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2">
        <div className="space-y-2 rounded-lg border border-border bg-card p-4">
          <p className="text-sm font-medium text-foreground">Mandatory / Preferred / Unspecified</p>
          <Bar label="Mandatory" value={result.importanceDistribution.mandatory} total={importanceTotal} />
          <Bar label="Preferred" value={result.importanceDistribution.preferred} total={importanceTotal} />
          <Bar label="Unspecified" value={result.importanceDistribution.unspecified} total={importanceTotal} />
        </div>
        <div className="space-y-2 rounded-lg border border-border bg-card p-4">
          <p className="text-sm font-medium text-foreground">Matched / Partial / Missing / Unverified</p>
          <Bar label="Matched" value={result.matchDistribution.met} total={matchTotal} />
          <Bar label="Partial" value={result.matchDistribution.partial} total={matchTotal} />
          <Bar label="Missing" value={result.matchDistribution.missing} total={matchTotal} />
          <Bar label="Unverified" value={result.matchDistribution.unverified} total={matchTotal} />
        </div>
      </div>

      {result.topSkillGaps.length > 0 && (
        <div className="space-y-2">
          <h3 className="text-sm font-semibold text-foreground">Your top skill gaps</h3>
          <div className="flex flex-wrap gap-2">
            {result.topSkillGaps.map((tech) => (
              <TechBadge key={tech.name} tech={tech} />
            ))}
          </div>
        </div>
      )}

      {result.technologyFrequency.length > 0 && (
        <div className="space-y-2">
          <h3 className="text-sm font-semibold text-foreground">
            Technology frequency <span className="text-muted-foreground">({result.technologyFrequency.length})</span>
          </h3>
          <div className="overflow-hidden rounded-lg border border-border bg-card">
            <table className="w-full text-sm">
              <thead className="border-b border-border bg-muted text-left text-xs uppercase text-muted-foreground">
                <tr>
                  <th className="px-3 py-2 font-medium">Technology</th>
                  <th className="px-3 py-2 font-medium">Postings</th>
                  <th className="px-3 py-2 font-medium">Mandatory</th>
                  <th className="px-3 py-2 font-medium">Met</th>
                  <th className="px-3 py-2 font-medium">Partial</th>
                  <th className="px-3 py-2 font-medium">Missing</th>
                </tr>
              </thead>
              <tbody>
                {result.technologyFrequency.map((tech) => (
                  <tr key={tech.name} className="border-b border-border last:border-0">
                    <td className="px-3 py-2 font-medium text-foreground">{tech.name}</td>
                    <td className="px-3 py-2 text-muted-foreground">{tech.occurrenceCount}</td>
                    <td className="px-3 py-2 text-muted-foreground">{tech.mandatoryCount}</td>
                    <td className="px-3 py-2 text-muted-foreground">{tech.metCount}</td>
                    <td className="px-3 py-2 text-muted-foreground">{tech.partialCount}</td>
                    <td className="px-3 py-2 text-muted-foreground">{tech.missingCount}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      <p className="text-xs text-muted-foreground">{result.disclaimer}</p>
    </div>
  )
}

function StatCard({ label, value }: { label: string; value: string | number }) {
  return (
    <div className="rounded-lg border border-border bg-card p-3">
      <p className="text-xs font-medium uppercase text-muted-foreground">{label}</p>
      <p className="mt-1 text-2xl font-semibold text-foreground">{value}</p>
    </div>
  )
}

function TechBadge({ tech }: { tech: TechnologyFrequency }) {
  const gapCount = tech.missingCount + tech.partialCount
  return (
    <Badge variant="warning">
      {tech.name} — gap in {gapCount}/{tech.occurrenceCount}
    </Badge>
  )
}
