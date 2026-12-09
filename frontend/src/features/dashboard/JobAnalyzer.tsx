import { Link2, Sparkles } from 'lucide-react'
import { useState } from 'react'
import { opportunitiesApi } from '@/api/opportunities'
import type { Opportunity } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Spinner } from '@/components/ui/spinner'
import { Textarea } from '@/components/ui/textarea'
import { OpportunityResult } from '@/features/dashboard/OpportunityResult'
import { ApiError } from '@/lib/apiClient'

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

/** Dashboard hero: paste a job link (or the description) and get one unified, personalized analysis. */
export function JobAnalyzer({
  opportunity,
  onOpportunityChange,
  onAnalyzed,
}: {
  opportunity: Opportunity | null
  onOpportunityChange: (opportunity: Opportunity | null) => void
  onAnalyzed?: () => void
}) {
  const [url, setUrl] = useState('')
  const [text, setText] = useState('')
  const [showText, setShowText] = useState(false)
  const [isAnalyzing, setIsAnalyzing] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [urlFailed, setUrlFailed] = useState(false)

  const shown = opportunity
  const canSubmit = (url.trim() !== '' || text.trim() !== '') && !isAnalyzing

  async function analyze(force = false) {
    setIsAnalyzing(true)
    setError(null)
    setUrlFailed(false)
    // A new analysis must never leave the previous result on screen: if it fails, nothing is shown as its result.
    onOpportunityChange(null)
    try {
      onOpportunityChange(await opportunitiesApi.analyze({ url: url.trim(), text: text.trim(), force }))
      onAnalyzed?.()
    } catch (err) {
      if (err instanceof ApiError && err.status === 422) {
        // The link could not be read: never guess — ask for the pasted description instead.
        setUrlFailed(true)
        setShowText(true)
      }
      setError(errorMessage(err))
    } finally {
      setIsAnalyzing(false)
    }
  }

  return (
    <section className="space-y-4 rounded-lg border border-secondary bg-card p-5 sm:p-6" aria-labelledby="analyzer-title">
      <div>
        <h2 id="analyzer-title" className="flex items-center gap-2 text-lg font-semibold text-foreground">
          <Sparkles className="h-5 w-5 text-primary" />
          AI Job Analyzer
        </h2>
        <p className="text-sm text-muted-foreground">
          Paste a job link. We compare it with your CV, skills, portfolio and network — nothing to fill in.
        </p>
      </div>

      <form
        className="space-y-3"
        onSubmit={(e) => {
          e.preventDefault()
          if (canSubmit) void analyze(false)
        }}
      >
        <div className="flex flex-col gap-2 sm:flex-row">
          <div className="relative flex-1">
            <Link2 className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground" />
            <Input
              aria-label="Job posting URL"
              type="url"
              inputMode="url"
              placeholder="https://… link to a job posting"
              className="pl-9"
              value={url}
              onChange={(e) => setUrl(e.target.value)}
              disabled={isAnalyzing}
            />
          </div>
          <Button type="submit" disabled={!canSubmit}>
            {isAnalyzing ? <Spinner /> : <Sparkles className="h-4 w-4" />}
            {isAnalyzing ? 'Analyzing…' : 'Analyze Opportunity'}
          </Button>
        </div>
        {!showText && (
          <button type="button" className="text-xs font-medium text-primary hover:underline" onClick={() => setShowText(true)}>
            Or paste the job description instead
          </button>
        )}
        {showText && (
          <Textarea
            aria-label="Job description text"
            rows={7}
            placeholder="Paste the full job description here…"
            value={text}
            onChange={(e) => setText(e.target.value)}
            disabled={isAnalyzing}
          />
        )}
      </form>

      {isAnalyzing && (
        <p role="status" className="text-sm text-muted-foreground">
          Reading the posting and comparing it with your profile — this can take up to a minute.
        </p>
      )}
      {error && (
        <div role="alert" className="space-y-1 rounded-md border border-destructive/30 bg-destructive/5 p-3 text-sm text-destructive">
          <p>{error}</p>
          {urlFailed && <p className="text-foreground">Paste the job description text above and analyze again — no result was created from the link.</p>}
        </div>
      )}

      {shown && (
        <div className="border-t border-border pt-5">
          <OpportunityResult key={shown.job.id} opportunity={shown} onChange={onOpportunityChange} />
          {canSubmit && (
            <div className="mt-4">
              <Button variant="outline" size="sm" onClick={() => void analyze(true)}>
                Re-analyze with current profile
              </Button>
            </div>
          )}
        </div>
      )}
    </section>
  )
}
