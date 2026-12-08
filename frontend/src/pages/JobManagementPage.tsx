import { Briefcase, Plus, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { jobApi } from '@/api/job'
import type { JobPosting, JobPostingInput, PagedResponse } from '@/api/types'
import { Button } from '@/components/ui/button'
import { ConfirmDialog } from '@/components/ui/confirm-dialog'
import { EmptyState } from '@/components/ui/empty-state'
import { Input } from '@/components/ui/input'
import { LoadingState } from '@/components/ui/spinner'
import { useToast } from '@/components/ui/toast'
import { ApiError } from '@/lib/apiClient'
import { BulkJobAnalysisSection } from '@/features/job/BulkJobAnalysisSection'
import { JobFormDialog } from '@/features/job/JobFormDialog'

export default function JobManagementPage() {
  const navigate = useNavigate()
  const { showSuccess, showError } = useToast()
  const [search, setSearch] = useState('')
  const [data, setData] = useState<PagedResponse<JobPosting> | null>(null)
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [dialogOpen, setDialogOpen] = useState(false)
  const [deleteTarget, setDeleteTarget] = useState<JobPosting | null>(null)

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
          <p className="text-sm text-muted-foreground">Track job postings and the applications linked to them.</p>
        </div>
        <Button onClick={() => setDialogOpen(true)}>
          <Plus className="h-4 w-4" />
          Add job posting
        </Button>
      </div>

      <Input
        placeholder="Search by company or position…"
        value={search}
        onChange={(e) => setSearch(e.target.value)}
        className="max-w-sm"
      />

      {error && <p className="text-sm text-destructive">{error}</p>}

      {isLoading ? (
        <LoadingState label="Loading job postings…" />
      ) : !data || data.items.length === 0 ? (
        <EmptyState icon={Briefcase} title="No job postings yet" description="Save a job posting to start tracking your application." />
      ) : (
        <div className="overflow-hidden rounded-lg border border-border bg-card">
          <table className="w-full text-sm">
            <thead className="border-b border-border bg-muted text-left text-xs uppercase text-muted-foreground">
              <tr>
                <th className="px-4 py-3 font-medium">Company</th>
                <th className="px-4 py-3 font-medium">Position</th>
                <th className="px-4 py-3 font-medium">Location</th>
                <th className="px-4 py-3 font-medium">Work mode</th>
                <th className="px-4 py-3 font-medium">Deadline</th>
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
                  <td className="px-4 py-3 text-right">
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

      <BulkJobAnalysisSection />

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
