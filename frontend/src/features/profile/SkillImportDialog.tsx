import { Upload } from 'lucide-react'
import { useState, type ChangeEvent } from 'react'
import { skillApi, type SkillImportResult } from '@/api/skill'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle, DialogTrigger } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import { ApiError } from '@/lib/apiClient'

const MAX_JSON_LENGTH = 1_000_000
const EXAMPLE = JSON.stringify([
  { name: 'TypeScript', category: 'Language', currentLevel: 2, notes: 'Optional note' },
  { name: 'Docker', category: 'DevOps', currentLevel: 3 },
], null, 2)

export default function SkillImportDialog({ onImported }: { onImported: () => void }) {
  const [open, setOpen] = useState(false)
  const [json, setJson] = useState('')
  const [preview, setPreview] = useState<SkillImportResult | null>(null)
  const [result, setResult] = useState<SkillImportResult | null>(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  function changeInput(value: string) {
    setJson(value)
    setPreview(null)
    setResult(null)
    setError('')
  }

  async function upload(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0]
    event.target.value = ''
    if (!file) return

    changeInput('')
    setBusy(true)
    try {
      if (file.size > MAX_JSON_LENGTH * 4) {
        setError('The JSON file is too large.')
        return
      }
      changeInput((await file.text()).replace(/^\uFEFF/, ''))
    } catch {
      setError('Could not read the JSON file.')
    } finally {
      setBusy(false)
    }
  }

  async function submit(isPreview: boolean) {
    setError('')
    setBusy(true)
    if (isPreview) {
      setPreview(null)
      setResult(null)
    }
    try {
      const response = await skillApi.importSkills(json, isPreview, isPreview ? undefined : preview?.accepted.map(({ row }) => row))
      if (isPreview) {
        setPreview(response)
      } else {
        setResult(response)
        if (response.importedCount > 0) onImported()
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not complete the skill import. Try again.')
    } finally {
      setBusy(false)
    }
  }

  const duplicates = preview?.duplicates ?? []
  const errors = [...(preview?.errors ?? []), ...(result?.errors ?? [])]
  const skippedCount = new Set(errors.filter(({ row }) => row > 0).map(({ row }) => row)).size

  return (
    <Dialog open={open} onOpenChange={(next) => {
      if (busy) return
      if (!next) changeInput('')
      setOpen(next)
    }}>
      <DialogTrigger asChild>
        <Button variant="outline" size="sm"><Upload className="h-4 w-4" />Import Skills</Button>
      </DialogTrigger>
      <DialogContent className="max-w-xl space-y-4">
        <DialogHeader>
          <DialogTitle>Import Skills</DialogTitle>
          <DialogDescription>
            Paste or upload a JSON array of up to 500 skills. Each skill needs a name and a current level (0–5);
            category and notes are optional. Skills you already have are never overwritten, and imported skills do
            not become learning goals.
          </DialogDescription>
        </DialogHeader>
        <details className="text-sm">
          <summary className="cursor-pointer text-primary">Example JSON</summary>
          <pre className="mt-2 overflow-auto rounded-md bg-muted p-3 text-xs">{EXAMPLE}</pre>
          <a href="/samples/skills-import-sample.json" download className="mt-2 inline-block text-primary hover:underline">
            Download sample file
          </a>
        </details>
        <div className="space-y-2">
          <Label htmlFor="skills-import-file">Upload JSON file</Label>
          <Input id="skills-import-file" type="file" accept=".json,application/json" disabled={busy} onChange={upload} />
          <Label htmlFor="skills-import-json">Skills JSON</Label>
          <Textarea id="skills-import-json" rows={6} value={json} disabled={busy} onChange={(event) => changeInput(event.target.value)} />
        </div>
        {preview && !result && (
          <section aria-label="Import preview" className="space-y-2 text-sm">
            <p role="status">{preview.accepted.length} skills ready to import.</p>
            <ul className="max-h-56 space-y-2 overflow-auto">
              {preview.accepted.map(({ row, skill }) => (
                <li key={row} className="rounded-md border border-border p-2">
                  <details>
                    <summary className="cursor-pointer break-words">Row {row} · {skill.name}</summary>
                    <pre className="mt-2 whitespace-pre-wrap break-words text-xs">{JSON.stringify(skill, null, 2)}</pre>
                  </details>
                </li>
              ))}
            </ul>
          </section>
        )}
        {duplicates.length > 0 && (
          <section aria-label="Duplicate skills" className="space-y-1 text-sm">
            <p className="font-medium text-foreground">
              {duplicates.length} already in your skills — your existing values are kept (nothing is overwritten):
            </p>
            <ul className="max-h-40 list-disc overflow-auto pl-5 text-muted-foreground">
              {duplicates.map((d) => (
                <li key={d.row}>
                  {d.name}: existing level {d.existingLevel}
                  {d.existingCategory ? ` (${d.existingCategory})` : ''} · file level {d.importedLevel}
                  {d.importedCategory ? ` (${d.importedCategory})` : ''}
                </li>
              ))}
            </ul>
          </section>
        )}
        {result && <p role="status" className="text-sm">Imported {result.importedCount} of {preview?.accepted.length} reviewed skills.</p>}
        {errors.length > 0 && (
          <section aria-label="Validation errors" className="text-sm text-destructive">
            <p>{skippedCount > 0 ? `${skippedCount} ${skippedCount === 1 ? 'row' : 'rows'} skipped` : 'Check the JSON input'}</p>
            <ul className="max-h-40 list-disc overflow-auto pl-5">
              {errors.map(({ row, field, message }, index) => (
                <li key={index}>{row > 0 && `Row ${row} · `}{field && `${field} · `}{message}</li>
              ))}
            </ul>
          </section>
        )}
        {error && <p role="alert" className="text-sm text-destructive">{error}</p>}
        <DialogFooter>
          <Button variant="outline" disabled={busy || !json.trim()} onClick={() => {
            if (json.length > MAX_JSON_LENGTH) {
              setError('Provide JSON of at most 1,000,000 characters.')
              return
            }
            void submit(true)
          }}>Preview</Button>
          <Button disabled={busy || !!result || !preview?.accepted.length} onClick={() => void submit(false)}>
            Import reviewed skills
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
