import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { analysisHistoryApi } from '@/api/bulkJobAnalysis'
import type { AnalysisHistoryEntry } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Input } from '@/components/ui/input'
import { LoadingState } from '@/components/ui/spinner'

/** Local calendar day (YYYY-MM-DD) of an instant, comparable with a date input. */
function day(instant: string): string {
  const d = new Date(instant)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

export function AnalysisHistoryPanel() {
  const [items, setItems] = useState<AnalysisHistoryEntry[] | null>(null)
  const [error, setError] = useState('')
  const [company, setCompany] = useState('')
  const [position, setPosition] = useState('')
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [minScore, setMinScore] = useState('')

  useEffect(() => {
    analysisHistoryApi.list().then(setItems).catch(() => setError('Could not load analysis history.'))
  }, [])

  // Newest first: the first row of an opportunity is its latest version, the rest are earlier ones.
  const totals = new Map<string, number>()
  items?.forEach((a) => totals.set(a.opportunityKey, (totals.get(a.opportunityKey) ?? 0) + 1))
  const seen = new Map<string, number>()
  const rows = (items ?? []).map((a) => {
    const index = seen.get(a.opportunityKey) ?? 0
    seen.set(a.opportunityKey, index + 1)
    return { ...a, version: (totals.get(a.opportunityKey) ?? 1) - index, versions: totals.get(a.opportunityKey) ?? 1, latest: index === 0 }
  })
  const shown = rows.filter(
    (a) =>
      a.company.toLowerCase().includes(company.trim().toLowerCase()) &&
      a.position.toLowerCase().includes(position.trim().toLowerCase()) &&
      (!from || day(a.createdAt) >= from) &&
      (!to || day(a.createdAt) <= to) &&
      (!minScore || (a.technicalScore !== null && a.technicalScore >= Number(minScore))),
  )

  return (
    <div className="space-y-3">
      <h2 className="text-lg font-semibold text-foreground">Analysis history</h2>
      <p className="text-sm text-muted-foreground">Every successful analysis, saved job or not. Earlier versions are kept.</p>
      <div className="flex flex-wrap items-end gap-2">
        <Input aria-label="Filter by company" placeholder="Company…" className="w-40" value={company} onChange={(e) => setCompany(e.target.value)} />
        <Input aria-label="Filter by position" placeholder="Position…" className="w-40" value={position} onChange={(e) => setPosition(e.target.value)} />
        <label className="text-xs text-muted-foreground">
          From
          <Input type="date" className="w-40" value={from} onChange={(e) => setFrom(e.target.value)} />
        </label>
        <label className="text-xs text-muted-foreground">
          To
          <Input type="date" className="w-40" value={to} onChange={(e) => setTo(e.target.value)} />
        </label>
        <Input aria-label="Minimum technical match score" type="number" min={0} max={100} placeholder="Min score %" className="w-32" value={minScore} onChange={(e) => setMinScore(e.target.value)} />
      </div>
      {error && <p className="text-sm text-destructive">{error}</p>}
      {!error && items === null && <LoadingState label="Loading history…" />}
      {items?.length === 0 && <p className="text-sm text-muted-foreground">No analyses yet.</p>}
      {items && items.length > 0 && shown.length === 0 && <p className="text-sm text-muted-foreground">No analyses match these filters.</p>}
      {shown.length > 0 && (
        <div className="max-h-96 overflow-auto rounded-lg border border-border bg-card">
          <table className="w-full text-sm">
            <thead className="border-b border-border bg-muted text-left text-xs uppercase text-muted-foreground">
              <tr>
                <th className="px-3 py-2 font-medium">Company</th>
                <th className="px-3 py-2 font-medium">Position</th>
                <th className="px-3 py-2 font-medium">Analyzed</th>
                <th className="px-3 py-2 font-medium">Score</th>
                <th className="px-3 py-2 font-medium">Status</th>
              </tr>
            </thead>
            <tbody>
              {shown.map((a) => (
                <tr key={a.analysisId} className="border-b border-border last:border-0 hover:bg-muted">
                  <td className="px-3 py-2 font-medium text-foreground">{a.company}</td>
                  <td className="px-3 py-2">
                    <Link to={`/jobs/${a.jobPostingId}`} className="text-primary hover:underline">
                      {a.position}
                    </Link>
                  </td>
                  <td className="px-3 py-2 text-muted-foreground">{new Date(a.createdAt).toLocaleString()}</td>
                  <td className="px-3 py-2 text-muted-foreground">{a.technicalScore != null ? `${a.technicalScore}%` : '—'}</td>
                  <td className="px-3 py-2">
                    <span className="flex flex-wrap gap-1">
                      {a.versions > 1 && (
                        <Badge variant="outline">
                          v{a.version}
                          {a.latest ? ' · latest' : ' · earlier'}
                        </Badge>
                      )}
                      {a.latest && (a.outdated ? <Badge variant="warning">Needs re-analysis</Badge> : <Badge variant="success">Current</Badge>)}
                      {!a.saved && <Badge variant="outline">Not saved</Badge>}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}
