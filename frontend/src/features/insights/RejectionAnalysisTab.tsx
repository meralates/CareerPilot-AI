import { useEffect, useState } from 'react'
import { intelligenceApi } from '@/api/intelligence'
import type { RejectionAnalysis, RejectionReason } from '@/api/types'
import { LoadingState } from '@/components/ui/spinner'
import { ChartCard, HorizontalBars } from '@/features/insights/Charts'
import { ApiError } from '@/lib/apiClient'

export const REJECTION_LABELS: Record<RejectionReason, string> = {
  INSUFFICIENT_EXPERIENCE: 'Insufficient experience',
  TECHNICAL_SKILL_GAP: 'Technical skill gap',
  LANGUAGE_REQUIREMENT: 'Language requirement',
  SALARY_MISMATCH: 'Salary mismatch',
  LOCATION_OR_WORK_MODEL: 'Location or work model',
  EDUCATION_REQUIREMENT: 'Education requirement',
  POSITION_CLOSED: 'Position closed',
  OTHER: 'Other',
  UNKNOWN: 'Unknown',
}

function Stat({ label, value, hint }: { label: string; value: number; hint?: string }) {
  return (
    <div className="rounded-lg border border-border bg-card p-4">
      <p className="text-sm text-muted-foreground">{label}</p>
      <p className="mt-1 text-2xl font-semibold text-foreground">{value}</p>
      {hint && <p className="mt-1 text-xs text-muted-foreground">{hint}</p>}
    </div>
  )
}

export function RejectionAnalysisTab() {
  const [data, setData] = useState<RejectionAnalysis | null>(null)
  const [error, setError] = useState('')
  useEffect(() => {
    intelligenceApi.rejections().then(setData).catch((e) => setError(e instanceof ApiError ? e.message : 'Failed to load the analysis.'))
  }, [])

  if (error) return <p className="text-sm text-destructive">{error}</p>
  if (!data) return <LoadingState label="Loading rejection analysis…" />

  return (
    <div className="space-y-5">
      <div className="grid grid-cols-2 gap-3 md:grid-cols-4">
        <Stat label="Submitted" value={data.submittedCount} />
        <Stat label="Rejected" value={data.rejectedCount} />
        <Stat label="No response yet" value={data.noResponseCount} hint="Not counted as rejections" />
        <Stat label="Reason not recorded" value={data.reasonNotRecordedCount} />
      </div>

      <ChartCard
        title="Reasons stated by companies"
        note={data.statedReasonsNote}
        empty={data.statedReasons.length === 0 ? 'No rejection reasons recorded yet. Add one on a rejected application.' : undefined}
      >
        <HorizontalBars label="Stated rejection reasons" data={data.statedReasons.map((r) => ({ label: REJECTION_LABELS[r.reason], count: r.count }))} />
      </ChartCard>

      {data.companyFeedback.length > 0 && (
        <ChartCard title="Company feedback (your records)">
          <ul className="space-y-2 text-sm">
            {data.companyFeedback.map((f) => (
              <li key={f.applicationId}>
                <span className="font-medium text-foreground">
                  {f.position} · {f.company}
                </span>
                {f.reason && <span className="text-muted-foreground"> — {REJECTION_LABELS[f.reason]}</span>}
                <p className="text-muted-foreground">{f.feedback}</p>
              </li>
            ))}
          </ul>
        </ChartCard>
      )}

      <ChartCard
        title="Possible mismatches (inferred, not stated by companies)"
        note={data.inferredNote}
        empty={data.possibleMismatches.length === 0 ? 'No analyzed rejected applications show recurring gaps.' : undefined}
      >
        <HorizontalBars label="Recurring skill gaps in rejected applications" data={data.possibleMismatches.map((m) => ({ label: m.name, count: m.count }))} />
        <p className="mt-2 text-xs text-muted-foreground">Based on {data.rejectedWithAnalysisCount} rejected application(s) that have a job analysis. These are possible mismatches, not confirmed reasons.</p>
      </ChartCard>
    </div>
  )
}
