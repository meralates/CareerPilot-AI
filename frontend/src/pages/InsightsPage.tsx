import { AlertCircle } from 'lucide-react'
import { useEffect, useState } from 'react'
import { insightsApi, type InsightsFilters } from '@/api/insights'
import type { ApplicationSource, ApplicationStatus, InsightsData, RateMetric } from '@/api/types'
import { Button } from '@/components/ui/button'
import { EmptyState } from '@/components/ui/empty-state'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { LoadingState } from '@/components/ui/spinner'
import { ChartCard, HorizontalBars, TimeSeriesChart } from '@/features/insights/Charts'
import { MarketSkillGapTab } from '@/features/insights/MarketSkillGapTab'
import { RejectionAnalysisTab } from '@/features/insights/RejectionAnalysisTab'
import { ApiError } from '@/lib/apiClient'
import { LineChart } from 'lucide-react'

const ALL = 'all'
const STATUSES: ApplicationStatus[] = ['APPLIED', 'ASSESSMENT', 'INTERVIEW', 'OFFER', 'REJECTED', 'WITHDRAWN']
const SOURCES: ApplicationSource[] = ['LINKEDIN', 'CAREER_SITE', 'NETWORK', 'DIRECT_CV', 'OTHER']

function MetricTile({ label, value, hint, warning }: { label: string; value: string; hint?: string; warning?: string }) {
  return (
    <div className="rounded-lg border border-border bg-card p-4">
      <p className="text-sm text-muted-foreground">{label}</p>
      <p className="mt-1 text-2xl font-semibold text-foreground">{value}</p>
      {hint && <p className="mt-1 text-xs text-muted-foreground">{hint}</p>}
      {warning && <p className="mt-1 text-xs font-medium text-warning">{warning}</p>}
    </div>
  )
}

function rateTile(label: string, metric: RateMetric) {
  return (
    <MetricTile
      label={label}
      value={metric.percentage === null ? '—' : `${metric.percentage}%`}
      hint={
        metric.percentage === null
          ? 'Not enough data yet'
          : `${metric.numerator} of ${metric.denominator} application${metric.denominator === 1 ? '' : 's'}`
      }
      warning={metric.smallSample ? 'Small sample size' : undefined}
    />
  )
}

function ApplicationPerformanceTab() {
  const [filters, setFilters] = useState<InsightsFilters>({})
  const [data, setData] = useState<InsightsData | null>(null)
  const [roleOptions, setRoleOptions] = useState<string[]>([])
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    let cancelled = false
    setIsLoading(true)
    setError(null)
    insightsApi
      .get(filters)
      .then((result) => {
        if (cancelled) return
        setData(result)
        setRoleOptions(result.filterOptions.targetRoles)
      })
      .catch((err) => !cancelled && setError(err instanceof ApiError ? err.message : 'Failed to load insights.'))
      .finally(() => !cancelled && setIsLoading(false))
    return () => {
      cancelled = true
    }
  }, [filters, reloadKey])

  const hasFilters = Object.values(filters).some(Boolean)
  const invalidRange = Boolean(filters.from && filters.to && filters.to < filters.from)

  function patch(next: Partial<InsightsFilters>) {
    setFilters((current) => ({ ...current, ...next }))
  }

  const metrics = data?.metrics

  return (
    <div className="space-y-6">
      <p className="text-sm text-muted-foreground">
        Calculated from your real applications. Saved jobs you have not applied to are not counted.
      </p>

      <div className="grid grid-cols-2 gap-3 rounded-lg border border-border bg-card p-4 md:grid-cols-3 xl:grid-cols-6">
        <div>
          <Label htmlFor="f-from">From</Label>
          <Input id="f-from" type="date" value={filters.from ?? ''} onChange={(e) => patch({ from: e.target.value || undefined })} />
        </div>
        <div>
          <Label htmlFor="f-to">To</Label>
          <Input id="f-to" type="date" value={filters.to ?? ''} onChange={(e) => patch({ to: e.target.value || undefined })} />
        </div>
        <div>
          <Label htmlFor="f-status">Status</Label>
          <Select value={filters.status ?? ALL} onValueChange={(v) => patch({ status: v === ALL ? undefined : (v as ApplicationStatus) })}>
            <SelectTrigger id="f-status">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value={ALL}>All statuses</SelectItem>
              {STATUSES.map((s) => (
                <SelectItem key={s} value={s}>
                  {s}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>
        <div>
          <Label htmlFor="f-source">Source</Label>
          <Select value={filters.source ?? ALL} onValueChange={(v) => patch({ source: v === ALL ? undefined : (v as ApplicationSource) })}>
            <SelectTrigger id="f-source">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value={ALL}>All sources</SelectItem>
              {SOURCES.map((s) => (
                <SelectItem key={s} value={s}>
                  {s}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>
        <div>
          <Label htmlFor="f-role">Target role</Label>
          <Select value={filters.targetRole ?? ALL} onValueChange={(v) => patch({ targetRole: v === ALL ? undefined : v })}>
            <SelectTrigger id="f-role">
              <SelectValue />
            </SelectTrigger>
            <SelectContent>
              <SelectItem value={ALL}>All roles</SelectItem>
              {roleOptions.map((r) => (
                <SelectItem key={r} value={r}>
                  {r}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        </div>
        <div className="flex items-end">
          <Button variant="outline" disabled={!hasFilters} onClick={() => setFilters({})}>
            Reset filters
          </Button>
        </div>
      </div>
      {invalidRange && <p className="text-sm text-destructive">The end date must not be before the start date.</p>}

      {error && (
        <div role="alert" className="flex items-center gap-2 rounded-lg border border-destructive/30 bg-destructive/5 p-4 text-sm text-destructive">
          <AlertCircle className="h-4 w-4" />
          {error}
          <Button variant="outline" size="sm" className="ml-auto" onClick={() => setReloadKey((k) => k + 1)}>
            Retry
          </Button>
        </div>
      )}

      {isLoading && !data ? (
        <LoadingState label="Calculating insights…" />
      ) : data && metrics ? (
        <div className={isLoading ? 'space-y-6 opacity-60 transition-opacity' : 'space-y-6'} aria-busy={isLoading}>
          {metrics.totalApplications === 0 ? (
            <EmptyState
              icon={LineChart}
              title={hasFilters ? 'No applications match these filters' : 'No applications yet'}
              description={
                hasFilters
                  ? 'Try widening the date range or clearing a filter.'
                  : 'Insights appear once you record a job as applied. Saved jobs are not counted.'
              }
            />
          ) : null}

          <div className="grid grid-cols-2 gap-4 lg:grid-cols-4">
            <MetricTile label="Total applications" value={String(metrics.totalApplications)} />
            <MetricTile label="Active applications" value={String(metrics.activeApplications)} hint="Applied, assessment or interview" />
            {rateTile('Response rate', metrics.responseRate)}
            {rateTile('Interview rate', metrics.interviewRate)}
            <MetricTile label="Offers" value={String(metrics.offerCount)} />
            <MetricTile label="Rejections" value={String(metrics.rejectionCount)} />
            <MetricTile
              label="Average response time"
              value={metrics.averageResponseTime.days === null ? '—' : `${metrics.averageResponseTime.days} days`}
              hint={
                metrics.averageResponseTime.sampleSize === 0
                  ? 'Not enough data yet (no company responses recorded)'
                  : `Based on ${metrics.averageResponseTime.sampleSize} company response${metrics.averageResponseTime.sampleSize === 1 ? '' : 's'}`
              }
              warning={metrics.averageResponseTime.smallSample ? 'Small sample size' : undefined}
            />
          </div>
          <p className="text-xs text-muted-foreground">
            Response rate counts only updates you mark as “Response from the company”. Your own status updates and automatic
            “application received” messages are not responses. Interview rate = applications that reached the Interview stage ÷ all
            applications.
          </p>

          {metrics.totalApplications > 0 && (
            <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
              <ChartCard
                title="Applications over time"
                note={data.granularity === 'WEEK' ? 'Per week (by application date)' : 'Per month (by application date)'}
              >
                <TimeSeriesChart data={data.applicationsOverTime} granularity={data.granularity} />
              </ChartCard>
              <ChartCard title="Application funnel" note="Applications that reached each stage, based on status history">
                <HorizontalBars
                  label="Application funnel"
                  data={data.funnel.map((f) => ({ label: f.stage, count: f.count }))}
                />
                <ul className="mt-2 flex flex-wrap gap-x-4 gap-y-1 text-xs text-muted-foreground">
                  {data.funnel.map((f) => (
                    <li key={f.stage}>
                      {f.stage}: {f.count}
                      {f.percentOfApplied !== null ? ` (${f.percentOfApplied}%)` : ''}
                    </li>
                  ))}
                </ul>
              </ChartCard>
              <ChartCard title="Status distribution" note="Current status">
                <HorizontalBars label="Status distribution" data={data.statusDistribution} />
              </ChartCard>
              <ChartCard title="Application sources">
                <HorizontalBars label="Application sources" data={data.sources} />
              </ChartCard>
              <ChartCard title="Applications by target role" note="Top 10 roles">
                <HorizontalBars label="Applications by target role" data={data.targetRoles} />
              </ChartCard>
              {data.seniority.length > 0 && (
                <ChartCard title="Applications by seniority" note="Only jobs with a seniority level">
                  <HorizontalBars label="Applications by seniority" data={data.seniority} />
                </ChartCard>
              )}
            </div>
          )}
        </div>
      ) : null}
    </div>
  )
}

type InsightsTab = 'performance' | 'market' | 'rejections'
const TABS: { value: InsightsTab; label: string }[] = [
  { value: 'performance', label: 'Application Performance' },
  { value: 'market', label: 'Market & Skill Gap' },
  { value: 'rejections', label: 'Rejection & Career Analysis' },
]

export default function InsightsPage() {
  const [tab, setTab] = useState<InsightsTab>('performance')
  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-foreground">Insights</h1>
        <p className="text-sm text-muted-foreground">Evidence from your own applications and analyzed job postings.</p>
      </div>
      <div role="tablist" className="flex flex-wrap gap-1 rounded-lg bg-secondary p-1">
        {TABS.map((t) => (
          <button
            key={t.value}
            role="tab"
            aria-selected={tab === t.value}
            onClick={() => setTab(t.value)}
            className={`rounded-md px-3 py-1.5 text-sm font-medium ${tab === t.value ? 'bg-card text-foreground shadow-sm' : 'text-muted-foreground'}`}
          >
            {t.label}
          </button>
        ))}
      </div>
      {tab === 'performance' && <ApplicationPerformanceTab />}
      {tab === 'market' && <MarketSkillGapTab />}
      {tab === 'rejections' && <RejectionAnalysisTab />}
    </div>
  )
}
