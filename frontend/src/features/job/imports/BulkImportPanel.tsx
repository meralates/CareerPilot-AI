import { Download, Upload } from 'lucide-react'
import { useState } from 'react'
import { jobImportApi, type ImportFormat } from '@/api/jobImport'
import type { BulkCommitResult, BulkPreview } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { ApiError } from '@/lib/apiClient'

export function BulkImportPanel({ onImported }: { onImported: () => void }) {
  const [format, setFormat] = useState<ImportFormat>('CSV')
  const [content, setContent] = useState('')
  const [fileName, setFileName] = useState('')
  const [preview, setPreview] = useState<BulkPreview | null>(null)
  const [result, setResult] = useState<BulkCommitResult | null>(null)
  const [includeDuplicates, setIncludeDuplicates] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  const run = async (fn: () => Promise<void>) => {
    setBusy(true)
    setError('')
    try {
      await fn()
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Something went wrong.')
    } finally {
      setBusy(false)
    }
  }

  async function onFile(file: File | undefined) {
    if (!file) return
    setResult(null)
    setPreview(null)
    setFileName(file.name)
    const fmt: ImportFormat = file.name.toLowerCase().endsWith('.json') ? 'JSON' : 'CSV'
    setFormat(fmt)
    const text = await file.text()
    setContent(text)
    await run(async () => setPreview(await jobImportApi.bulkPreview(fmt, text)))
  }

  return (
    <div className="space-y-4">
      <p className="text-sm text-muted-foreground">
        Import any number of postings (up to 200 per file) from JSON or CSV. Importing only saves jobs — it never starts a paid analysis.
      </p>
      <div className="flex flex-wrap items-center gap-2">
        <Button variant="outline" size="sm" onClick={() => run(() => jobImportApi.downloadSample('CSV'))}>
          <Download className="h-4 w-4" />
          Sample CSV
        </Button>
        <Button variant="outline" size="sm" onClick={() => run(() => jobImportApi.downloadSample('JSON'))}>
          <Download className="h-4 w-4" />
          Sample JSON
        </Button>
        <label className="inline-flex h-9 cursor-pointer items-center gap-2 rounded-md bg-primary px-3 text-sm font-medium text-primary-foreground">
          <Upload className="h-4 w-4" />
          Choose file
          <input aria-label="Import file" type="file" accept=".csv,.json,text/csv,application/json" className="sr-only" onChange={(e) => onFile(e.target.files?.[0])} />
        </label>
        {fileName && <span className="text-sm text-muted-foreground">{fileName} ({format})</span>}
      </div>
      {error && <p className="text-sm text-destructive">{error}</p>}

      {preview && !result && (
        <div className="space-y-3 rounded-lg border border-border bg-card p-4">
          <div className="flex flex-wrap gap-2 text-sm">
            <Badge>{preview.totalRows} rows</Badge>
            <Badge variant="success">{preview.validCount} valid</Badge>
            <Badge variant="warning">{preview.duplicateCount} duplicates</Badge>
            <Badge variant="destructive">{preview.invalidCount} invalid</Badge>
          </div>
          <div className="max-h-64 overflow-auto rounded-md border border-border">
            <table className="w-full text-xs">
              <thead className="bg-muted text-left uppercase text-muted-foreground">
                <tr>
                  <th className="px-2 py-1">Row</th>
                  <th className="px-2 py-1">Company</th>
                  <th className="px-2 py-1">Position</th>
                  <th className="px-2 py-1">Status</th>
                </tr>
              </thead>
              <tbody>
                {preview.rows.map((r) => (
                  <tr key={r.rowNumber} className="border-t border-border">
                    <td className="px-2 py-1">{r.rowNumber}</td>
                    <td className="px-2 py-1">{r.company ?? '—'}</td>
                    <td className="px-2 py-1">{r.position ?? '—'}</td>
                    <td className="px-2 py-1">
                      {r.status}
                      {r.errors.length > 0 && <span className="text-destructive"> — {r.errors.join('; ')}</span>}
                      {r.duplicateOf && <span className="text-muted-foreground"> — duplicate of {r.duplicateOf}</span>}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {preview.duplicateCount > 0 && (
            <label className="flex items-center gap-2 text-sm">
              <input type="checkbox" className="h-4 w-4 accent-primary" checked={includeDuplicates} onChange={(e) => setIncludeDuplicates(e.target.checked)} />
              Import duplicates anyway
            </label>
          )}
          <Button
            disabled={busy || preview.validCount + (includeDuplicates ? preview.duplicateCount : 0) === 0}
            onClick={() =>
              run(async () => {
                setResult(await jobImportApi.bulkCommit(format, content, includeDuplicates))
                onImported()
              })
            }
          >
            {busy ? 'Importing…' : 'Import valid rows'}
          </Button>
        </div>
      )}

      {result && (
        <div className="space-y-2 rounded-lg border border-border bg-card p-4 text-sm">
          <p className="font-medium text-foreground">Import report</p>
          <p>
            Created {result.createdCount} · skipped duplicates {result.skippedDuplicateCount} · failed {result.failedCount} (of {result.totalRows})
          </p>
          {result.failed.map((f) => (
            <p key={f.rowNumber} className="text-xs text-destructive">
              Row {f.rowNumber}: {f.errors.join('; ')}
            </p>
          ))}
          <p className="text-xs text-muted-foreground">
            No analysis was started. Pick the jobs you want to analyze in the Analysis tab.
          </p>
        </div>
      )}
    </div>
  )
}
