import { Briefcase, Plus, Sparkles, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { bulkJobAnalysisApi } from '@/api/bulkJobAnalysis'
import { jobApi } from '@/api/job'
import type { JobPosting, JobPostingAnalysisStatus, JobPostingInput, PagedResponse } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button, buttonVariants } from '@/components/ui/button'
import { ConfirmDialog } from '@/components/ui/confirm-dialog'
import { EmptyState } from '@/components/ui/empty-state'
import { Input } from '@/components/ui/input'
import { LoadingState } from '@/components/ui/spinner'
import { useToast } from '@/components/ui/toast'
import { ApiError } from '@/lib/apiClient'
import { ApplicationsPanel } from '@/features/job/ApplicationsPanel'
import { AnalysisHistoryPanel } from '@/features/job/AnalysisHistoryPanel'
import { BulkJobAnalysisSection } from '@/features/job/BulkJobAnalysisSection'
import { JobFormDialog } from '@/features/job/JobFormDialog'

type JobTab = 'jobs' | 'analysis' | 'applications'
const JOB_TABS: { value: JobTab; label: string; hint: string }[] = [
  { value: 'jobs', label: 'Saved Jobs', hint: 'Postings you saved. A saved job is not an application — open one to start tracking an application.' },
  { value: 'analysis', label: 'Analysis History', hint: 'Past analyses, plus Bulk Job Analysis to compare postings using results you already have.' },
  { value: 'applications', label: 'Applications', hint: 'Application statuses, history, interview dates and company feedback.' },
]

export default function JobManagementPage() {
  const navigate = useNavigate()
  const { showSuccess, showError } = useToast()
  const [search, setSearch] = useState('')
  const [data, setData] = useState<PagedResponse<JobPosting> | null>(null)
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [dialogOpen, setDialogOpen] = useState(false)
  const [deleteTarget, setDeleteTarget] = useState<JobPosting | null>(null)
  const [tab, setTab] = useState<JobTab>('jobs')
  const [statuses, setStatuses] = useState<Map<number, JobPostingAnalysisStatus>>(new Map())

  useEffect(() => {
    bulkJobAnalysisApi
      .candidates()
      .then((list) => setStatuses(new Map(list.map((c) => [c.jobPostingId, c]))))
      .catch(() => undefined)
  }, [data])

  function reload() {
    setIsLoading(true)
    setError(null)
    jobApi
      .search({ search: search || undefined })
      .then(setData)
      .catch((err) => setError(err instanceof ApiError ? err.message : 'Failed to load job postings.'))
      .finally(() => setIsLoading(false))
  }

  useEffect(() => {
    const timeout = setTimeout(reload, 250)
    return () => clearTimeout(timeout)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [search])

  async function handleCreate(input: JobPostingInput) {
    await jobApi.create(input)
    showSuccess('Job posting added.')
    reload()
  }

  async function handleDelete() {
    if (!deleteTarget) return
    try {
      await jobApi.remove(deleteTarget.id)
      showSuccess('Job posting deleted.')
      reload()
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not delete this job posting.')
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-foreground">Job Management</h1>
          <p className="text-sm text-muted-foreground">Your saved jobs, analysis history and applications.</p>
        </div>
        <Link to="/" className={buttonVariants()}>
          <Sparkles className="h-4 w-4" />
          Analyze a new job
        </Link>
      </div>

      <div role="tablist" className="flex flex-wrap gap-1 rounded-lg bg-secondary p-1">
        {JOB_TABS.map((t) => (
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
      <p className="text-sm text-muted-foreground">{JOB_TABS.find((t) => t.value === tab)?.hint}</p>

      {tab === 'jobs' && (
        <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
      <Input
        placeholder="Search by company or position…"
        value={search}
        onChange={(e) => setSearch(e.target.value)}
        className="max-w-sm"
      />
        <Button variant="ghost" size="sm" onClick={() => setDialogOpen(true)}>
          <Plus className="h-4 w-4" />
          Add manually
        </Button>
      </div>

      {error && <p className="text-sm text-destructive">{error}</p>}

      {isLoading ? (
        <LoadingState label="Loading job postings…" />
      ) : !data || data.items.length === 0 ? (
        <EmptyState icon={Briefcase} title="No job postings yet" description="Analyze a posting on the Dashboard and choose Save Opportunity." />
      ) : (
        <div className="overflow-x-auto rounded-lg border border-border bg-card">
          <table className="w-full text-sm">
            <thead className="border-b border-border bg-muted text-left text-xs uppercase text-muted-foreground">
              <tr>
                <th className="px-4 py-3 font-medium">Company</th>
                <th className="px-4 py-3 font-medium">Position</th>
                <th className="px-4 py-3 font-medium">Location</th>
                <th className="px-4 py-3 font-medium">Work mode</th>
                <th className="px-4 py-3 font-medium">Deadline</th>
                <th className="px-4 py-3 font-medium">Analysis</th>
                <th className="px-4 py-3" />
              </tr>
            </thead>
            <tbody>
              {data.items.map((job) => (
                <tr
                  key={job.id}
                  className="cursor-pointer border-b border-border last:border-0 hover:bg-muted"
                  onClick={() => navigate(`/jobs/${job.id}`)}
                >
                  <td className="px-4 py-3 font-medium text-foreground">{job.company}</td>
                  <td className="px-4 py-3 text-foreground">{job.position}</td>
                  <td className="px-4 py-3 text-muted-foreground">{job.location ?? '—'}</td>
                  <td className="px-4 py-3 text-muted-foreground">{job.workMode?.replace('_', '-') ?? '—'}</td>
                  <td className="px-4 py-3 text-muted-foreground">{job.deadline ?? '—'}</td>
                  <td className="whitespace-nowrap px-4 py-3">
                    <AnalysisBadge status={statuses.get(job.id)} />
                  </td>
                  <td className="whitespace-nowrap px-4 py-3 text-right">
                    <Link
                      to={`/jobs/${job.id}`}
                      className="mr-2 text-xs font-medium text-primary hover:underline"
                      onClick={(e) => e.stopPropagation()}
                    >
                      Track application
                    </Link>
                    <Button
                      variant="ghost"
                      size="sm"
                      aria-label="Delete"
                      onClick={(e) => {
                        e.stopPropagation()
                        setDeleteTarget(job)
                      }}
                    >
                      <Trash2 className="h-4 w-4 text-destructive" />
                    </Button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

        </div>
      )}
      {tab === 'analysis' && (
        <div className="space-y-8">
          <AnalysisHistoryPanel />
          <BulkJobAnalysisSection />
        </div>
      )}
      {tab === 'applications' && <ApplicationsPanel />}

      <JobFormDialog open={dialogOpen} onOpenChange={setDialogOpen} onSubmit={handleCreate} />

      <ConfirmDialog
        open={deleteTarget !== null}
        onOpenChange={(open) => !open && setDeleteTarget(null)}
        title="Delete job posting?"
        description={`This will permanently remove "${deleteTarget?.position}" at "${deleteTarget?.company}" and its applications. This cannot be undone.`}
        onConfirm={handleDelete}
      />
    </div>
  )
}

function AnalysisBadge({ status }: { status: JobPostingAnalysisStatus | undefined }) {
  if (!status) return <span className="text-muted-foreground">—</span>
  if (!status.hasAnalysis) return <Badge variant="outline">Not analyzed</Badge>
  return status.outdated ? <Badge variant="warning">Needs re-analysis</Badge> : <Badge variant="success">Analyzed</Badge>
}
