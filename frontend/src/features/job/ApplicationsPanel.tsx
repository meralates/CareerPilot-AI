import { ClipboardList } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { applicationApi } from '@/api/application'
import type { Application } from '@/api/types'
import { EmptyState } from '@/components/ui/empty-state'
import { LoadingState } from '@/components/ui/spinner'
import { ApplicationStatusBadge } from '@/features/job/statusBadge'
import { formatInstantIstanbul } from '@/lib/istanbul'

/** All application records; status changes and scheduling stay on the job's own page. */
export function ApplicationsPanel() {
  const [items, setItems] = useState<Application[] | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    applicationApi.list().then(setItems).catch(() => setError('Could not load applications.'))
  }, [])

  if (error) return <p className="text-sm text-destructive">{error}</p>
  if (items === null) return <LoadingState label="Loading applications…" />
  if (items.length === 0)
    return <EmptyState icon={ClipboardList} title="No applications yet" description="Open a saved job to start tracking an application." />

  return (
    <ul className="space-y-2">
      {items.map((a) => (
        <li key={a.id} className="rounded-lg border border-border bg-card p-3 text-sm">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <p className="font-medium text-foreground">
                {a.position} <span className="text-muted-foreground">· {a.company}</span>
              </p>
              <p className="text-xs text-muted-foreground">
                {a.appliedDate ? `Applied ${a.appliedDate}` : 'Not applied yet'}
                {a.interviewDates.length > 0 && ` · Interview: ${a.interviewDates.map(formatInstantIstanbul).join(', ')}`}
              </p>
            </div>
            <div className="flex items-center gap-3">
              <ApplicationStatusBadge status={a.status} />
              <Link to={`/jobs/${a.jobPostingId}`} className="text-xs font-medium text-primary hover:underline">
                Manage
              </Link>
            </div>
          </div>
          {(a.rejectionReason || a.companyFeedback) && (
            <p className="mt-1 text-xs text-muted-foreground">
              Company feedback: {[a.rejectionReason?.replaceAll('_', ' '), a.companyFeedback].filter(Boolean).join(' — ')}
            </p>
          )}
          {a.statusHistory.length > 0 && (
            <details className="mt-1 text-xs text-muted-foreground">
              <summary className="cursor-pointer">Status history ({a.statusHistory.length})</summary>
              <ul className="mt-1 space-y-0.5 pl-4">
                {a.statusHistory.map((e) => (
                  <li key={e.id}>
                    {formatInstantIstanbul(e.eventAt)} — {e.status}
                    {e.notes ? ` · ${e.notes}` : ''}
                  </li>
                ))}
              </ul>
            </details>
          )}
        </li>
      ))}
    </ul>
  )
}
