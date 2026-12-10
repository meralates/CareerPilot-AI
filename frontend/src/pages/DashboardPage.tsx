import { AlertCircle, CalendarDays, Gauge, Plus, Sparkles, Target, UserPlus } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { dashboardApi } from '@/api/dashboard'
import { opportunitiesApi } from '@/api/opportunities'
import { profileApi } from '@/api/profile'
import type { DashboardData, Opportunity } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { buttonVariants } from '@/components/ui/button'
import { LoadingState } from '@/components/ui/spinner'
import { CareerRecommendations } from '@/features/dashboard/CareerRecommendations'
import { JobAnalyzer } from '@/features/dashboard/JobAnalyzer'
import { SectionCard } from '@/features/dashboard/SectionCard'
import { ApplicationStatusBadge } from '@/features/job/statusBadge'
import { ApiError } from '@/lib/apiClient'
import { formatIsoDate } from '@/lib/istanbul'

const QUICK_ACTIONS = [
  { label: 'Add Job', to: '/jobs', icon: Plus },
  { label: 'Add Contact', to: '/network', icon: UserPlus },
  { label: 'Update Skills', to: '/development', icon: Sparkles },
  { label: 'View Career Roadmap', to: '/development', icon: Target },
  { label: 'View Calendar', to: '/calendar', icon: CalendarDays },
]

function greeting(fullName: string | null): string {
  const first = fullName?.trim().split(/\s+/)[0]
  return first ? `Welcome back, ${first}` : 'Welcome back'
}

function StatTile({ label, value, hint, to }: { label: string; value: string; hint?: string; to: string }) {
  return (
    <Link to={to} className="rounded-lg border border-border bg-card p-5 transition-colors hover:bg-muted/50">
      <p className="text-sm text-muted-foreground">{label}</p>
      <p className="mt-2 text-2xl font-semibold text-foreground">{value}</p>
      {hint && <p className="mt-1 text-xs text-muted-foreground">{hint}</p>}
    </Link>
  )
}

function ProgressBar({ percent, label }: { percent: number; label: string }) {
  return (
    <div
      role="progressbar"
      aria-label={label}
      aria-valuenow={percent}
      aria-valuemin={0}
      aria-valuemax={100}
      className="h-2 w-full overflow-hidden rounded-full bg-muted"
    >
      <div className="h-full rounded-full bg-primary" style={{ width: `${percent}%` }} />
    </div>
  )
}

/** Gerçek verilerden türetilen (AI'sız) "sıradaki aksiyonlar": gecikmiş takip, en yakın mülakat, yakın son tarih. */
function nextActions(data: DashboardData): { key: string; text: string; to: string }[] {
  const actions: { key: string; text: string; to: string }[] = []
  const overdue = data.followUps.find((f) => f.overdue)
  if (overdue) {
    actions.push({
      key: 'followup',
      text: `Follow up with ${overdue.contactName} (due ${formatIsoDate(overdue.followUpDate)})`,
      to: `/network/${overdue.contactId}`,
    })
  }
  const interview = data.upcomingInterviews[0]
  if (interview) {
    actions.push({
      key: 'interview',
      text: `Prepare for your ${interview.company} interview on ${formatIsoDate(interview.date)} at ${interview.time.slice(0, 5)}`,
      to: `/jobs/${interview.jobPostingId}`,
    })
  }
  const deadline = data.upcomingDeadlines.find((d) => d.daysLeft <= 7)
  if (deadline) {
    actions.push({
      key: 'deadline',
      text: `Apply to ${deadline.company} — deadline ${deadline.daysLeft === 0 ? 'is today' : `in ${deadline.daysLeft} day${deadline.daysLeft === 1 ? '' : 's'}`}`,
      to: `/jobs/${deadline.jobPostingId}`,
    })
  }
  return actions
}

function PageShell({
  children,
  fullName = null,
  careerGoal,
}: {
  children: React.ReactNode
  fullName?: string | null
  careerGoal?: string | null
}) {
  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-foreground">{greeting(fullName)}</h1>
        {careerGoal !== undefined && (
          <p className="text-sm text-muted-foreground">
            {careerGoal ? (
              <>
                Working towards: <span className="font-medium text-foreground">{careerGoal}</span>
              </>
            ) : (
              <>
                Add your target position in <Link to="/profile" className="text-primary hover:underline">My Profile</Link> to personalise this page.
              </>
            )}
          </p>
        )}
      </div>
      {children}
    </div>
  )
}

export default function DashboardPage() {
  const [data, setData] = useState<DashboardData | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [isLoading, setIsLoading] = useState(true)
  const [fullName, setFullName] = useState<string | null>(null)
  const [opportunity, setOpportunity] = useState<Opportunity | null>(null)
  const [reloadKey, setReloadKey] = useState(0)

  const loadDashboard = useCallback(() => {
    dashboardApi
      .get()
      .then(setData)
      .catch((err) => setError(err instanceof ApiError ? err.message : 'Failed to load the dashboard.'))
      .finally(() => setIsLoading(false))
  }, [])

  async function openAnalysis(jobPostingId: number) {
    try {
      setOpportunity(await opportunitiesApi.get(jobPostingId))
    } catch {
      setOpportunity(null) // older analysis without a unified result: the job page shows it
    }
  }

  const afterAnalysis = useCallback(() => {
    setReloadKey((k) => k + 1)
    loadDashboard()
  }, [loadDashboard])

  useEffect(() => {
    // The greeting is cosmetic: a profile failure must not break the dashboard (and never fakes data).
    profileApi
      .get()
      .then((profile) => setFullName(profile.fullName))
      .catch(() => setFullName(null))
    loadDashboard()
  }, [loadDashboard])

  if (isLoading) return <PageShell fullName={fullName}><LoadingState label="Loading your dashboard…" /></PageShell>
  if (error || !data) {
    return (
      <PageShell fullName={fullName}>
      <div role="alert" className="flex items-center gap-2 rounded-lg border border-destructive/30 bg-destructive/5 p-4 text-sm text-destructive">
        <AlertCircle className="h-4 w-4" />
        {error ?? 'Failed to load the dashboard.'}
      </div>
      </PageShell>
    )
  }

  const { overview } = data
  const actions = nextActions(data)
  const learning = overview.learningProgress
  const isBrandNew =
    overview.totalApplications === 0 &&
    data.upcomingDeadlines.length === 0 &&
    data.followUps.length === 0 &&
    data.learningGoals.length === 0 &&
    !data.roadmap &&
    data.recentAnalyses.length === 0

  return (
    <PageShell fullName={fullName} careerGoal={data.careerGoal}>
      <JobAnalyzer opportunity={opportunity} onOpportunityChange={setOpportunity} onAnalyzed={afterAnalysis} />

      <CareerRecommendations reloadKey={reloadKey} careerGoal={data.careerGoal} />

      <SectionCard
        title="Recent Job Analyses"
        to="/jobs"
        linkLabel="Job Management"
        empty="No job analyses yet. Paste a job link above to get your first one."
        isEmpty={data.recentAnalyses.length === 0}
      >
        <ul className="divide-y divide-border">
          {data.recentAnalyses.map((a) => (
            <li key={a.analysisId} className="flex flex-wrap items-center justify-between gap-x-3 gap-y-1 py-2">
              <button type="button" onClick={() => void openAnalysis(a.jobPostingId)} className="min-w-0 text-left text-sm hover:underline">
                <span className="font-medium text-foreground">{a.company}</span>
                <span className="block truncate text-xs text-muted-foreground">{a.position}</span>
              </button>
              <span className="flex flex-wrap items-center gap-2 text-xs text-muted-foreground">
                {a.saved === false && <Badge variant="outline">Not saved</Badge>}
                {a.outdated && <Badge variant="warning">Outdated</Badge>}
                {(a.earlierVersions ?? 0) > 0 && (
                  <Link to="/jobs" className="hover:underline">
                    +{a.earlierVersions} earlier in history
                  </Link>
                )}
                {a.technicalScore !== null ? `Technical score ${a.technicalScore}` : 'No score'}
                <Link to={`/jobs/${a.jobPostingId}`} className="font-medium text-primary hover:underline">
                  Open
                </Link>
              </span>
            </li>
          ))}
        </ul>
      </SectionCard>

      {isBrandNew && (
        <div className="flex items-start gap-3 rounded-lg border border-secondary bg-accent p-5 text-sm text-accent-foreground">
          <Gauge className="mt-0.5 h-4 w-4 shrink-0" />
          <p>Your dashboard fills in from your real activity. Start by analyzing a job posting above.</p>
        </div>
      )}

      {actions.length > 0 && (
        <section className="rounded-lg border border-secondary bg-accent p-5">
          <h2 className="mb-2 text-sm font-semibold text-accent-foreground">Recommended Next Actions</h2>
          <ul className="space-y-1.5 text-sm">
            {actions.map((action) => (
              <li key={action.key}>
                <Link to={action.to} className="text-accent-foreground hover:underline">
                  {action.text}
                </Link>
              </li>
            ))}
          </ul>
        </section>
      )}

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <SectionCard title="Upcoming Interviews" to="/calendar" linkLabel="Calendar" empty="No interviews scheduled yet." isEmpty={data.upcomingInterviews.length === 0}>
          <ul className="divide-y divide-border">
            {data.upcomingInterviews.map((i, index) => (
              <li key={`${i.applicationId}-${index}`} className="flex items-center justify-between gap-3 py-2">
                <Link to={`/jobs/${i.jobPostingId}`} className="min-w-0 text-sm hover:underline">
                  <span className="font-medium text-foreground">{i.company}</span>
                  <span className="block truncate text-xs text-muted-foreground">{i.position}</span>
                </Link>
                <span className="shrink-0 text-xs text-muted-foreground">
                  {formatIsoDate(i.date)} · {i.time.slice(0, 5)}
                </span>
              </li>
            ))}
          </ul>
        </SectionCard>

        <SectionCard title="Upcoming Deadlines" to="/calendar" linkLabel="Calendar" empty="No upcoming deadlines." isEmpty={data.upcomingDeadlines.length === 0}>
          <ul className="divide-y divide-border">
            {data.upcomingDeadlines.map((d) => (
              <li key={d.jobPostingId} className="flex items-center justify-between gap-3 py-2">
                <Link to={`/jobs/${d.jobPostingId}`} className="min-w-0 text-sm hover:underline">
                  <span className="font-medium text-foreground">{d.company}</span>
                  <span className="block truncate text-xs text-muted-foreground">{d.position}</span>
                </Link>
                <span className="shrink-0 text-xs text-muted-foreground">
                  {formatIsoDate(d.deadline)}
                  <Badge variant={d.daysLeft <= 3 ? 'warning' : 'outline'} className="ml-2">
                    {d.daysLeft === 0 ? 'Today' : `${d.daysLeft}d`}
                  </Badge>
                </span>
              </li>
            ))}
          </ul>
        </SectionCard>
      </div>

      <div className="grid grid-cols-2 gap-3 lg:grid-cols-5" aria-label="Application statistics">
        <StatTile label="Active Applications" value={String(overview.activeApplications)} to="/jobs" />
        <StatTile label="Upcoming Interviews" value={String(overview.upcomingInterviews)} to="/calendar" />
        <StatTile label="Network Follow-ups" value={String(overview.pendingFollowUps)} to="/network" />
        <StatTile
          label="Active Learning Goals"
          value={String(learning.inProgressGoals)}
          hint={learning.inProgressGoals === 0 ? 'No active goals' : undefined}
          to="/development"
        />
        <StatTile
          label="Roadmap Progress"
          value={`${learning.percent ?? 0}%`}
          hint={
            learning.tasksTotal > 0
              ? `${learning.tasksDone} of ${learning.tasksTotal} tasks done`
              : 'No roadmap tasks yet'
          }
          to="/development"
        />
      </div>

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <SectionCard title="Recent Applications" to="/jobs" empty="No applications yet." emptyAction={{ label: 'Open job management', to: '/jobs' }} isEmpty={data.recentApplications.length === 0}>
          <ul className="divide-y divide-border">
            {data.recentApplications.map((a) => (
              <li key={a.applicationId} className="flex items-center justify-between gap-3 py-2">
                <Link to={`/jobs/${a.jobPostingId}`} className="min-w-0 text-sm hover:underline">
                  <span className="font-medium text-foreground">{a.company}</span>
                  <span className="block truncate text-xs text-muted-foreground">{a.position}</span>
                </Link>
                <ApplicationStatusBadge status={a.status} />
              </li>
            ))}
          </ul>
        </SectionCard>

        <SectionCard title="Network follow-ups" to="/network" empty="No follow-ups pending." emptyAction={{ label: 'Add a contact', to: '/network' }} isEmpty={data.followUps.length === 0}>
          <ul className="divide-y divide-border">
            {data.followUps.map((f) => (
              <li key={f.contactId} className="flex items-center justify-between gap-3 py-2">
                <Link to={`/network/${f.contactId}`} className="min-w-0 text-sm hover:underline">
                  <span className="font-medium text-foreground">{f.contactName}</span>
                  {f.company && <span className="block truncate text-xs text-muted-foreground">{f.company}</span>}
                </Link>
                <span className="shrink-0 text-xs text-muted-foreground">
                  {formatIsoDate(f.followUpDate)}
                  {f.overdue && (
                    <Badge variant="destructive" className="ml-2">
                      Overdue
                    </Badge>
                  )}
                </span>
              </li>
            ))}
          </ul>
        </SectionCard>

        <SectionCard title="Active learning goals" to="/development" empty="Create your first learning goal." emptyAction={{ label: 'Open career development', to: '/development' }} isEmpty={data.learningGoals.length === 0}>
          <ul className="divide-y divide-border">
            {data.learningGoals.map((g) => (
              <li key={g.skillId} className="py-2 text-sm">
                <div className="flex items-center justify-between gap-3">
                  <span className="font-medium text-foreground">{g.name}</span>
                  <span className="text-xs text-muted-foreground">
                    Level {g.currentLevel} → {g.targetLevel}
                    {g.targetDate ? ` · by ${formatIsoDate(g.targetDate)}` : ''}
                  </span>
                </div>
                {g.learningGoal && <p className="truncate text-xs text-muted-foreground">{g.learningGoal}</p>}
              </li>
            ))}
          </ul>
        </SectionCard>

        <SectionCard
          title="Career Development Progress"
          to="/development"
          linkLabel="Open"
          empty="No roadmap yet." emptyAction={{ label: 'Generate a career roadmap', to: '/development' }}
          isEmpty={!data.roadmap}
        >
          {data.roadmap && (
            <div className="space-y-2 text-sm">
              <p className="font-medium text-foreground">
                {data.roadmap.targetRole}
                <span className="ml-2 text-xs font-normal text-muted-foreground">{data.roadmap.horizonMonths}-month plan</span>
              </p>
              {data.roadmap.percent === null ? (
                <p className="text-xs text-muted-foreground">This roadmap has no tracked tasks.</p>
              ) : (
                <>
                  <ProgressBar percent={data.roadmap.percent} label="Roadmap progress" />
                  <p className="text-xs text-muted-foreground">
                    {data.roadmap.tasksDone} of {data.roadmap.tasksTotal} tasks done ({data.roadmap.percent}%)
                  </p>
                </>
              )}
              {data.roadmap.outdated && <Badge variant="warning">Outdated — your profile changed</Badge>}
            </div>
          )}
        </SectionCard>
      </div>

      <div className="flex flex-wrap gap-2">
        {QUICK_ACTIONS.map(({ label, to, icon: Icon }) => (
          <Link key={label} to={to} className={buttonVariants({ variant: 'outline', size: 'sm' })}>
            <Icon className="h-4 w-4" />
            {label}
          </Link>
        ))}
      </div>
    </PageShell>
  )
}
