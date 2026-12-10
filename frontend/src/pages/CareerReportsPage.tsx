import { AlertTriangle, FileText, Sparkles, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { reportsApi } from '@/api/intelligence'
import type { CareerReport, CareerReportSummary, ReportItem } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { ConfirmDialog } from '@/components/ui/confirm-dialog'
import { EmptyState } from '@/components/ui/empty-state'
import { LoadingState } from '@/components/ui/spinner'
import { ApiError } from '@/lib/apiClient'

function msg(e: unknown) {
  if (e instanceof ApiError) {
    if (e.status === 503) return 'AI is not configured yet. Set OPENROUTER_API_KEY and OPENROUTER_MODEL on the backend.'
    if (e.status === 429) return 'Too many AI requests right now. Please wait a moment and try again.'
    return e.message
  }
  return 'Something went wrong.'
}

function Section({ title, items }: { title: string; items: ReportItem[] }) {
  if (items.length === 0) return null
  return (
    <section className="rounded-lg border border-border bg-card p-4">
      <h3 className="text-sm font-semibold text-foreground">{title}</h3>
      <ul className="mt-2 space-y-2">
        {items.map((i, idx) => (
          <li key={idx} className="text-sm">
            <p className="flex flex-wrap items-center gap-2 font-medium text-foreground">
              {i.title}
              {i.basis && <Badge variant="outline">{i.basis === 'JOB_DEMAND' ? 'From job demand' : 'From your profile'}</Badge>}
            </p>
            {i.detail && <p className="text-muted-foreground">{i.detail}</p>}
            {i.evidence && <p className="text-xs text-muted-foreground">Evidence: {i.evidence}</p>}
          </li>
        ))}
      </ul>
    </section>
  )
}

export default function CareerReportsPage() {
  const [history, setHistory] = useState<CareerReportSummary[] | null>(null)
  const [report, setReport] = useState<CareerReport | null>(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [toDelete, setToDelete] = useState<CareerReportSummary | null>(null)

  async function refresh() {
    setHistory(await reportsApi.list())
  }

  useEffect(() => {
    refresh().catch((e) => setError(msg(e)))
  }, [])

  async function generate(force: boolean) {
    setBusy(true)
    setError('')
    try {
      setReport(await reportsApi.generate(force))
      await refresh()
    } catch (e) {
      setError(msg(e))
    } finally {
      setBusy(false)
    }
  }

  async function open(id: number) {
    setError('')
    try {
      setReport(await reportsApi.get(id))
    } catch (e) {
      setError(msg(e))
    }
  }

  const r = report?.report
  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-foreground">Career Reports</h1>
          <p className="text-sm text-muted-foreground">
            An evidence-based summary of your position, gaps and next steps. A report is generated only when you ask — one AI call, saved with its date.
          </p>
        </div>
        <Button onClick={() => generate(false)} disabled={busy}>
          <Sparkles className="h-4 w-4" />
          {busy ? 'Generating…' : 'Generate report'}
        </Button>
      </div>

      {error && (
        <div className="flex items-start gap-2 rounded-lg border border-border bg-accent p-3 text-sm text-accent-foreground">
          <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
          {error}
        </div>
      )}

      {report && r && (
        <div className="space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-muted-foreground">
            <span>
              Generated {new Date(report.generatedAt).toLocaleString()} · {report.modelUsed}
              {report.cached ? ' · reused saved result (same data)' : ''}
            </span>
            <Button size="sm" variant="outline" onClick={() => generate(true)} disabled={busy}>
              Regenerate as new report
            </Button>
          </div>
          <p className="text-xs text-muted-foreground">
            Based on {report.snapshot.skillCount} skills, {report.snapshot.analyzedJobs} analyzed jobs and {report.snapshot.submittedApplications} submitted applications.
          </p>
          {r.dataLimitations.length > 0 && (
            <div className="rounded-lg border border-warning/30 bg-warning/10 p-3 text-sm text-warning">
              <p className="font-medium">Data limitations</p>
              <ul className="list-disc pl-5">
                {r.dataLimitations.map((l) => (
                  <li key={l}>{l}</li>
                ))}
              </ul>
            </div>
          )}
          {r.currentCareerPosition && <Section title="Current career position" items={[r.currentCareerPosition]} />}
          <Section title="Strengths" items={r.strengths} />
          <Section title="Priority skill gaps" items={r.prioritySkillGaps} />
          <Section title="Recurring mandatory requirements" items={r.recurringMandatoryRequirements} />
          <Section title="Suitable target roles" items={r.suitableTargetRoles} />
          <Section title="Application strategy" items={r.applicationStrategy} />
          <Section title="Learning priorities" items={r.learningPriorities} />
          <Section title="Next actions" items={r.nextActions} />
          <p className="text-xs text-muted-foreground">{report.disclaimer}</p>
        </div>
      )}

      <section className="space-y-2">
        <h2 className="text-lg font-semibold text-foreground">Report history</h2>
        {history === null && !error && <LoadingState label="Loading reports…" />}
        {history?.length === 0 && (
          <EmptyState icon={FileText} title="No reports yet" description="Generate your first report once you have skills, analyzed jobs or applications." />
        )}
        {history?.map((h) => (
          <div key={h.id} className="flex items-center justify-between gap-2 rounded-lg border border-border bg-card p-3">
            <button className="text-left" onClick={() => open(h.id)}>
              <p className="text-sm font-medium text-foreground">{new Date(h.generatedAt).toLocaleString()}</p>
              <p className="text-xs text-muted-foreground">
                {h.analyzedJobs} analyzed jobs · {h.submittedApplications} applications · {h.modelUsed}
              </p>
            </button>
            <Button variant="ghost" size="sm" aria-label="Delete report" onClick={() => setToDelete(h)}>
              <Trash2 className="h-4 w-4 text-destructive" />
            </Button>
          </div>
        ))}
      </section>

      <ConfirmDialog
        open={toDelete !== null}
        onOpenChange={(o) => !o && setToDelete(null)}
        title="Delete this report?"
        description="The saved report will be permanently removed."
        onConfirm={async () => {
          if (!toDelete) return
          await reportsApi.remove(toDelete.id)
          if (report?.id === toDelete.id) setReport(null)
          await refresh()
        }}
      />
    </div>
  )
}
