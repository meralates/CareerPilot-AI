import { useState } from 'react'
import { intelligenceApi } from '@/api/intelligence'
import type { Application, RejectionReason } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import { useToast } from '@/components/ui/toast'
import { REJECTION_LABELS } from '@/features/insights/RejectionAnalysisTab'
import { ApiError } from '@/lib/apiClient'

/** Optional, company-stated rejection information. Leaving it empty is always fine; no reply is not a rejection. */
export function RejectionFeedbackEditor({ application, onChanged }: { application: Application; onChanged: (a: Application) => void }) {
  const { showSuccess, showError } = useToast()
  const [reason, setReason] = useState<RejectionReason | ''>(application.rejectionReason ?? '')
  const [feedback, setFeedback] = useState(application.companyFeedback ?? '')
  const [busy, setBusy] = useState(false)

  async function save() {
    setBusy(true)
    try {
      await intelligenceApi.saveFeedback(application.id, reason || null, feedback.trim())
      onChanged({ ...application, rejectionReason: reason || null, companyFeedback: feedback.trim() || null })
      showSuccess('Rejection details saved.')
    } catch (e) {
      showError(e instanceof ApiError ? e.message : 'Could not save the rejection details.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="mt-3 space-y-2 rounded-md border border-border bg-secondary p-3">
      <p className="text-sm font-medium text-foreground">Rejection details (optional)</p>
      <p className="text-xs text-muted-foreground">Record only what the company told you. Don&apos;t guess — leave it as Unknown if no reason was given.</p>
      <div className="space-y-1">
        <Label htmlFor={`rej-${application.id}`}>Stated reason</Label>
        <select
          id={`rej-${application.id}`}
          className="h-9 w-full rounded-md border border-input bg-card px-2 text-sm"
          value={reason}
          onChange={(e) => setReason(e.target.value as RejectionReason | '')}
        >
          <option value="">Not recorded</option>
          {(Object.keys(REJECTION_LABELS) as RejectionReason[]).map((r) => (
            <option key={r} value={r}>
              {REJECTION_LABELS[r]}
            </option>
          ))}
        </select>
      </div>
      <div className="space-y-1">
        <Label htmlFor={`fb-${application.id}`}>Company feedback</Label>
        <Textarea id={`fb-${application.id}`} rows={2} value={feedback} onChange={(e) => setFeedback(e.target.value)} />
      </div>
      <Button size="sm" onClick={save} disabled={busy}>
        {busy ? 'Saving…' : 'Save rejection details'}
      </Button>
    </div>
  )
}
