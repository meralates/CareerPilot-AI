import { Search } from 'lucide-react'
import { useEffect, useState } from 'react'
import { jobImportApi } from '@/api/jobImport'
import type { DiscoveredJob } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { ApiError } from '@/lib/apiClient'

export function DiscoveryPanel({ onSaved }: { onSaved: () => void }) {
  const [status, setStatus] = useState<{ enabled: boolean; provider: string; note: string } | null>(null)
  const [keyword, setKeyword] = useState('')
  const [location, setLocation] = useState('')
  const [workMode, setWorkMode] = useState('')
  const [results, setResults] = useState<{ job: DiscoveredJob; alreadySaved: boolean }[] | null>(null)
  const [saved, setSaved] = useState<Set<string>>(new Set())
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    jobImportApi.discoveryStatus().then(setStatus).catch(() => undefined)
  }, [])

  async function search() {
    setBusy(true)
    setError('')
    try {
      setResults(await jobImportApi.discoverySearch(keyword, location, workMode))
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Search failed.')
    } finally {
      setBusy(false)
    }
  }

  async function save(job: DiscoveredJob) {
    try {
      await jobImportApi.discoverySave(job)
      setSaved((s) => new Set(s).add(job.externalId ?? job.url ?? ''))
      onSaved()
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Could not save this job.')
    }
  }

  return (
    <div className="space-y-4">
      <div className="rounded-lg border border-border bg-secondary p-3 text-sm text-muted-foreground">
        {status ? (
          <>
            Source: <span className="font-medium text-foreground">{status.provider}</span> — {status.note}
          </>
        ) : (
          'Checking discovery source…'
        )}
      </div>
      {status?.enabled && (
        <>
          <div className="grid gap-2 sm:grid-cols-4">
            <Input aria-label="Keyword or role" placeholder="Keyword or role" value={keyword} onChange={(e) => setKeyword(e.target.value)} />
            <Input aria-label="Location" placeholder="Location" value={location} onChange={(e) => setLocation(e.target.value)} />
            <select aria-label="Work model" className="h-10 rounded-md border border-input bg-card px-3 text-sm" value={workMode} onChange={(e) => setWorkMode(e.target.value)}>
              <option value="">Any work model</option>
              <option value="REMOTE">Remote</option>
              <option value="HYBRID">Hybrid</option>
              <option value="ON_SITE">On-site</option>
            </select>
            <Button onClick={search} disabled={busy}>
              <Search className="h-4 w-4" />
              {busy ? 'Searching…' : 'Search'}
            </Button>
          </div>
          {error && <p className="text-sm text-destructive">{error}</p>}
          {results && results.length === 0 && <p className="text-sm text-muted-foreground">No matching postings were found in the source feed.</p>}
          <div className="space-y-2">
            {results?.map(({ job, alreadySaved }) => {
              const key = job.externalId ?? job.url ?? ''
              const done = alreadySaved || saved.has(key)
              return (
                <div key={key} className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-border bg-card p-3">
                  <div>
                    <p className="text-sm font-medium text-foreground">{job.title}</p>
                    <p className="text-xs text-muted-foreground">
                      {job.company} · {job.location ?? 'Location n/a'}
                      {job.remote ? ' · Remote' : ''}
                    </p>
                  </div>
                  {done ? <Badge variant="success">In My Jobs</Badge> : <Button size="sm" variant="outline" onClick={() => save(job)}>Save to My Jobs</Button>}
                </div>
              )
            })}
          </div>
        </>
      )}
    </div>
  )
}
