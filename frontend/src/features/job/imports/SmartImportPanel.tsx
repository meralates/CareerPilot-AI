import { AlertTriangle, Sparkles } from 'lucide-react'
import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { jobImportApi } from '@/api/jobImport'
import type { JobPostingInput, SmartImportPreview, WorkMode } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import { ApiError } from '@/lib/apiClient'

const field = 'h-10 w-full rounded-md border border-input bg-card px-3 text-sm'

function msg(e: unknown) {
  if (e instanceof ApiError) {
    if (e.status === 503) return 'AI is not configured yet. Set OPENROUTER_API_KEY and OPENROUTER_MODEL on the backend.'
    return e.message
  }
  return 'Something went wrong.'
}

export function SmartImportPanel({ onSaved }: { onSaved: () => void }) {
  const navigate = useNavigate()
  const [text, setText] = useState('')
  const [url, setUrl] = useState('')
  const [preview, setPreview] = useState<SmartImportPreview | null>(null)
  const [form, setForm] = useState<JobPostingInput | null>(null)
  const [techs, setTechs] = useState('')
  const [busy, setBusy] = useState<'extract' | 'save' | 'analyze' | null>(null)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  async function extract() {
    setError('')
    setNotice('')
    setBusy('extract')
    try {
      const p = await jobImportApi.extract(text, url)
      setPreview(p)
      setTechs(p.technicalRequirements.join(', '))
      setForm({
        company: p.company ?? '',
        position: p.position ?? '',
        seniority: p.seniority,
        location: p.location,
        workMode: p.workMode,
        employmentType: p.employmentType,
        experienceRequirements: p.experienceRequirements,
        source: p.source,
        url: p.url,
        deadline: p.deadline,
        fullText: p.fullText,
      })
    } catch (e) {
      setError(msg(e))
    } finally {
      setBusy(null)
    }
  }

  async function save(analyze: boolean) {
    if (!form) return
    if (!form.company.trim() || !form.position.trim()) return setError('Company and position are required before saving.')
    setError('')
    setBusy(analyze ? 'analyze' : 'save')
    try {
      const input = { ...form, technicalRequirements: techs.split(',').map((t) => t.trim()).filter(Boolean) }
      const res = await jobImportApi.saveSmart(input, analyze)
      onSaved()
      if (analyze && res.analysisError) {
        setNotice(`Job saved, but the analysis failed: ${res.analysisError}`)
        setPreview(null)
        setForm(null)
        setText('')
      } else {
        navigate(`/jobs/${res.job.id}`)
      }
    } catch (e) {
      setError(msg(e))
    } finally {
      setBusy(null)
    }
  }

  const set = (patch: Partial<JobPostingInput>) => setForm((f) => (f ? { ...f, ...patch } : f))

  return (
    <div className="space-y-4">
      <p className="text-sm text-muted-foreground">
        Paste a job posting and AI extracts the fields for you to review. Missing information stays empty — nothing is invented.
        Extraction uses one AI call; saving does not.
      </p>
      {!form && (
        <div className="space-y-3 rounded-lg border border-border bg-card p-4">
          <div className="space-y-1">
            <Label htmlFor="si-text">Job posting text</Label>
            <Textarea id="si-text" rows={8} value={text} onChange={(e) => setText(e.target.value)} />
          </div>
          <div className="space-y-1">
            <Label htmlFor="si-url">Posting URL (optional)</Label>
            <Input id="si-url" value={url} onChange={(e) => setUrl(e.target.value)} />
          </div>
          <Button onClick={extract} disabled={busy !== null || text.trim().length < 20}>
            <Sparkles className="h-4 w-4" />
            {busy === 'extract' ? 'Extracting…' : 'Extract with AI'}
          </Button>
        </div>
      )}
      {error && (
        <div className="flex items-start gap-2 rounded-lg border border-border bg-accent p-3 text-sm text-accent-foreground">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
          {error}
        </div>
      )}
      {notice && <p className="text-sm text-warning">{notice}</p>}

      {preview && form && (
        <div className="space-y-3 rounded-lg border border-border bg-card p-4">
          <h3 className="text-sm font-semibold text-foreground">Review extracted fields</h3>
          {preview.duplicateJobId && (
            <p className="text-sm text-warning">
              A similar job is already saved (#{preview.duplicateJobId}). Saving again creates a second copy.
            </p>
          )}
          {preview.missingFields.length > 0 && (
            <div className="flex flex-wrap items-center gap-1 text-sm text-muted-foreground">
              Not found in the text:
              {preview.missingFields.map((m) => (
                <Badge key={m} variant="warning">
                  {m}
                </Badge>
              ))}
            </div>
          )}
          {preview.warnings.map((w) => (
            <p key={w} className="text-xs text-muted-foreground">
              • {w}
            </p>
          ))}
          <div className="grid gap-3 sm:grid-cols-2">
            <div className="space-y-1">
              <Label htmlFor="si-company">Company</Label>
              <Input id="si-company" value={form.company} onChange={(e) => set({ company: e.target.value })} />
            </div>
            <div className="space-y-1">
              <Label htmlFor="si-position">Position</Label>
              <Input id="si-position" value={form.position} onChange={(e) => set({ position: e.target.value })} />
            </div>
            <div className="space-y-1">
              <Label htmlFor="si-location">Location</Label>
              <Input id="si-location" value={form.location ?? ''} onChange={(e) => set({ location: e.target.value || null })} />
            </div>
            <div className="space-y-1">
              <Label htmlFor="si-mode">Work model</Label>
              <select id="si-mode" className={field} value={form.workMode ?? ''} onChange={(e) => set({ workMode: (e.target.value || null) as WorkMode | null })}>
                <option value="">Not specified</option>
                <option value="REMOTE">Remote</option>
                <option value="HYBRID">Hybrid</option>
                <option value="ON_SITE">On-site</option>
              </select>
            </div>
            <div className="space-y-1">
              <Label htmlFor="si-type">Employment type</Label>
              <Input id="si-type" value={form.employmentType ?? ''} onChange={(e) => set({ employmentType: e.target.value || null })} />
            </div>
            <div className="space-y-1">
              <Label htmlFor="si-seniority">Seniority</Label>
              <Input id="si-seniority" value={form.seniority ?? ''} onChange={(e) => set({ seniority: e.target.value || null })} />
            </div>
            <div className="space-y-1">
              <Label htmlFor="si-exp">Experience requirements</Label>
              <Input id="si-exp" value={form.experienceRequirements ?? ''} onChange={(e) => set({ experienceRequirements: e.target.value || null })} />
            </div>
            <div className="space-y-1">
              <Label htmlFor="si-deadline">Deadline</Label>
              <Input id="si-deadline" type="date" value={form.deadline ?? ''} onChange={(e) => set({ deadline: e.target.value || null })} />
            </div>
            <div className="space-y-1 sm:col-span-2">
              <Label htmlFor="si-tech">Technical requirements (comma separated)</Label>
              <Input id="si-tech" value={techs} onChange={(e) => setTechs(e.target.value)} />
            </div>
          </div>
          <div className="flex flex-wrap gap-2">
            <Button variant="outline" onClick={() => save(false)} disabled={busy !== null}>
              {busy === 'save' ? 'Saving…' : 'Save Job'}
            </Button>
            <Button onClick={() => save(true)} disabled={busy !== null}>
              {busy === 'analyze' ? 'Saving & analyzing…' : 'Save & Analyze'}
            </Button>
            <Button variant="ghost" onClick={() => { setPreview(null); setForm(null) }} disabled={busy !== null}>
              Start over
            </Button>
          </div>
          <p className="text-xs text-muted-foreground">Save & Analyze makes one additional AI call. The job is kept even if the analysis fails.</p>
        </div>
      )}
    </div>
  )
}
