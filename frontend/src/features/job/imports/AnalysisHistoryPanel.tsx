import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { jobImportApi } from '@/api/jobImport'
import type { AnalysisHistoryEntry } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { LoadingState } from '@/components/ui/spinner'

export function AnalysisHistoryPanel() {
  const [items, setItems] = useState<AnalysisHistoryEntry[] | null>(null)
  const [error, setError] = useState('')
  useEffect(() => {
    jobImportApi.history().then(setItems).catch(() => setError('Could not load analysis history.'))
  }, [])
  return (
    <div className="space-y-2">
      <h2 className="text-lg font-semibold text-foreground">Job Analysis history</h2>
      <p className="text-sm text-muted-foreground">Every saved analysis, newest first. Open a job to view or re-run its analysis.</p>
      {error && <p className="text-sm text-destructive">{error}</p>}
      {!error && items === null && <LoadingState label="Loading history…" />}
      {items?.length === 0 && <p className="text-sm text-muted-foreground">No analyses yet.</p>}
      {items?.map((a) => (
        <Link key={a.analysisId} to={`/jobs/${a.jobPostingId}`} className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-border bg-card p-3 hover:bg-secondary">
          <div>
            <p className="text-sm font-medium text-foreground">{a.position}</p>
            <p className="text-xs text-muted-foreground">
              {a.company} · {new Date(a.createdAt).toLocaleString()}
            </p>
          </div>
          <div className="flex gap-1">
            {a.technicalScore != null && <Badge>Score {a.technicalScore}</Badge>}
            {a.coverageRate != null && <Badge variant="outline">Coverage {Math.round(a.coverageRate)}%</Badge>}
            {a.outdated && <Badge variant="warning">Outdated</Badge>}
          </div>
        </Link>
      ))}
    </div>
  )
}
