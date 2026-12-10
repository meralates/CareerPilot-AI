import { Link2, Pencil, Plus, RefreshCw, Sparkles } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { jobApi } from '@/api/job'
import { opportunitiesApi } from '@/api/opportunities'
import type { Opportunity } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Spinner } from '@/components/ui/spinner'
import { Textarea } from '@/components/ui/textarea'
import { OpportunityResult } from '@/features/dashboard/OpportunityResult'
import { ApiError } from '@/lib/apiClient'
import { detectInput, isLinkedInUrl, LINKEDIN_MESSAGE } from '@/lib/smartInput'

function errorMessage(err: unknown): string {
  if (err instanceof ApiError) {
    if (err.status === 503) return 'AI is not configured yet. Set OPENROUTER_API_KEY and OPENROUTER_MODEL on the backend.'
    if (err.status === 429) return 'Too many AI requests right now. Please wait a moment and try again.'
    if (err.status === 504) return 'The AI request timed out. Please try again.'
    if (err.status === 502) return 'The AI response could not be used. Please try again, or paste the job description text.'
    return err.message
  }
  return 'Something went wrong while analyzing this job.'
}

const MAX_FIELD_HEIGHT_PX = 200

/** Dashboard hero: one smart field — paste a job link or the full description and get one unified, personalized analysis. */
export function JobAnalyzer({
  opportunity,
  onOpportunityChange,
  onAnalyzed,
}: {
  opportunity: Opportunity | null
  onOpportunityChange: (opportunity: Opportunity | null) => void
  onAnalyzed?: () => void
}) {
  const [value, setValue] = useState('')
  const [isAnalyzing, setIsAnalyzing] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [pasteHint, setPasteHint] = useState(false)
  const [editing, setEditing] = useState(false)
  // The input that produced a result, tied to its job so another opened analysis never reuses it.
  const source = useRef<{ jobId: number; input: string } | null>(null)
  const resultRef = useRef<HTMLDivElement>(null)
  const fieldRef = useRef<HTMLTextAreaElement>(null)

  const kind = detectInput(value)
  const canSubmit = kind !== 'empty' && !isAnalyzing
  // With a result on screen the posting text is folded away; the user reopens it explicitly.
  const showForm = !opportunity || editing
  const resultId = opportunity?.job.id
  const analyzedAt = opportunity?.meta.analyzedAt

  // A new or newly opened result: fold the input and take the user straight to it.
  useEffect(() => {
    if (resultId === undefined) return
    setEditing(false)
    setError(null)
    resultRef.current?.scrollIntoView?.({ behavior: 'smooth', block: 'start' })
    resultRef.current?.focus({ preventScroll: true })
  }, [resultId, analyzedAt])

  // The field grows with its content (up to a limit) so a pasted description stays readable.
  useEffect(() => {
    const el = fieldRef.current
    if (!el) return
    el.style.height = 'auto'
    el.style.height = `${Math.min(el.scrollHeight, MAX_FIELD_HEIGHT_PX)}px`
  }, [value, showForm])

  async function analyze(input: string, force = false) {
    setError(null)
    setPasteHint(false)
    // A new analysis must never leave the previous result on screen: if it fails, nothing is shown as its result.
    onOpportunityChange(null)
    if (isLinkedInUrl(input)) {
      // LinkedIn does not allow automated access: no request is made, the user is asked for the pasted description.
      setError(LINKEDIN_MESSAGE)
      setPasteHint(true)
      fieldRef.current?.focus()
      return
    }
    setIsAnalyzing(true)
    try {
      const result = await opportunitiesApi.analyze({ input: input.trim(), force })
      source.current = { jobId: result.job.id, input }
      setValue(input)
      onOpportunityChange(result)
      onAnalyzed?.()
    } catch (err) {
      if (err instanceof ApiError && err.status === 422) {
        // The link could not be read: never guess — ask for the pasted description instead.
        setPasteHint(true)
      }
      setError(errorMessage(err))
    } finally {
      setIsAnalyzing(false)
    }
  }

  async function sourceInput(jobId: number): Promise<string> {
    if (source.current?.jobId === jobId) return source.current.input
    return (await jobApi.get(jobId)).fullText
  }

  async function withSource(jobId: number, then: (input: string) => void) {
    try {
      then(await sourceInput(jobId))
    } catch (err) {
      setError(errorMessage(err))
    }
  }

  function editDescription(jobId: number) {
    void withSource(jobId, (input) => {
      setValue(input)
      setEditing(true)
    })
  }

  function reanalyze(jobId: number) {
    void withSource(jobId, (input) => void analyze(input, true))
  }

  function analyzeAnother() {
    source.current = null
    setValue('')
    setError(null)
    setPasteHint(false)
    setEditing(false)
    onOpportunityChange(null)
    // The field is rendered again on the next frame.
    requestAnimationFrame(() => fieldRef.current?.focus())
  }

  return (
    <section className="space-y-4 rounded-lg border border-secondary bg-card p-5 sm:p-6" aria-labelledby="analyzer-title">
      <div>
        <h2 id="analyzer-title" className="flex items-center gap-2 text-lg font-semibold text-foreground">
          <Sparkles className="h-5 w-5 text-primary" />
          AI Job Analyzer
        </h2>
        <p className="text-sm text-muted-foreground">
          Paste a job link or the full description. We compare it with your CV, skills, portfolio and network — nothing to fill in.
        </p>
      </div>

      {opportunity && !editing && (
        <div className="flex flex-wrap items-center gap-2">
          <Button type="button" variant="outline" size="sm" onClick={() => editDescription(opportunity.job.id)}>
            <Pencil className="h-4 w-4" />
            Edit Job Description
          </Button>
          <Button type="button" variant="outline" size="sm" onClick={analyzeAnother}>
            <Plus className="h-4 w-4" />
            Analyze Another Job
          </Button>
          {!opportunity.meta.rulesOutdated && (
            <Button type="button" variant="ghost" size="sm" onClick={() => reanalyze(opportunity.job.id)}>
              <RefreshCw className="h-4 w-4" />
              Re-analyze
            </Button>
          )}
        </div>
      )}

      {showForm && <form
        className="space-y-3"
        onSubmit={(e) => {
          e.preventDefault()
          if (canSubmit) void analyze(value, false)
        }}
      >
        <Textarea
          ref={fieldRef}
          aria-label="Job link or description"
          rows={2}
          placeholder="Paste a job posting link or the full job description..."
          className="resize-none overflow-y-auto"
          value={value}
          onChange={(e) => setValue(e.target.value)}
          disabled={isAnalyzing}
        />
        <div className="flex flex-wrap items-center justify-between gap-2">
          <p className="flex items-center gap-1.5 text-xs text-muted-foreground" aria-live="polite">
            {kind === 'url' && (
              <>
                <Link2 className="h-3.5 w-3.5" /> Link detected
              </>
            )}
            {kind === 'text' && `Job description detected (${value.trim().length.toLocaleString()} characters)`}
            {kind === 'empty' && 'A link or the pasted text both work.'}
          </p>
          <Button type="submit" disabled={!canSubmit}>
            {isAnalyzing ? <Spinner /> : <Sparkles className="h-4 w-4" />}
            {isAnalyzing ? 'Analyzing…' : 'Analyze Opportunity'}
          </Button>
        </div>
      </form>}

      {isAnalyzing && (
        <p role="status" className="text-sm text-muted-foreground">
          Reading the posting and comparing it with your profile — this can take up to a minute.
        </p>
      )}
      {error && (
        <div role="alert" className="space-y-1 rounded-md border border-destructive/30 bg-destructive/5 p-3 text-sm text-destructive">
          <p>{error}</p>
          {pasteHint && (
            <p className="text-foreground">
              Replace the link with the job description text in the box above and analyze again — no result was created from the link.
            </p>
          )}
        </div>
      )}

      {opportunity && (
        <div ref={resultRef} tabIndex={-1} className="scroll-mt-4 border-t border-border pt-5 outline-none">
          <OpportunityResult
            key={opportunity.job.id}
            opportunity={opportunity}
            onChange={onOpportunityChange}
            onReanalyze={() => reanalyze(opportunity.job.id)}
          />
        </div>
      )}
    </section>
  )
}
