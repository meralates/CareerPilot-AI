import type { JobAnalysis, RequirementItem, RequirementMatchStatus } from '@/api/types'
import { Badge } from '@/components/ui/badge'

const STATUS_VARIANT: Record<RequirementMatchStatus, 'success' | 'warning' | 'destructive' | 'outline'> = {
  MET: 'success',
  PARTIAL: 'warning',
  MISSING: 'destructive',
  UNVERIFIED: 'outline',
}

const STATUS_LABEL: Record<RequirementMatchStatus, string> = {
  MET: 'Met',
  PARTIAL: 'Partial',
  MISSING: 'Missing',
  UNVERIFIED: 'Not verified',
}

const BASIS_LABEL: Record<string, string> = {
  DIRECT: 'Direct experience',
  SELF_RATED: 'Self-rated level only',
  RELATED: 'Related technology only',
  NONE: 'No evidence found',
}

/** One row per requirement; alternatives ("A or B") are shown together because any one of them is enough. */
type Row = { key: string; items: RequirementItem[] }

function toRows(requirements: RequirementItem[]): Row[] {
  const rows: Row[] = []
  const byGroup = new Map<string, Row>()
  for (const r of requirements) {
    if (r.alternativeGroup) {
      const existing = byGroup.get(r.alternativeGroup)
      if (existing) {
        existing.items.push(r)
        continue
      }
      const row = { key: `g-${r.alternativeGroup}`, items: [r] }
      byGroup.set(r.alternativeGroup, row)
      rows.push(row)
    } else {
      rows.push({ key: `r-${r.id}`, items: [r] })
    }
  }
  return rows
}

function EligibilityPill({ label, status }: { label: string; status: RequirementMatchStatus | null }) {
  return (
    <div className="rounded-md border border-border p-2.5 text-sm">
      <p className="text-xs text-muted-foreground">{label}</p>
      {status === null ? (
        <p className="mt-0.5 text-muted-foreground">Not specified</p>
      ) : (
        <Badge variant={STATUS_VARIANT[status]} className="mt-0.5">
          {status === 'MISSING' ? 'Not met' : STATUS_LABEL[status]}
        </Badge>
      )}
    </div>
  )
}

function RequirementCard({ row }: { row: Row }) {
  const group = row.items.length > 1
  return (
    <li className="rounded-md border border-border p-3 text-sm">
      {group && <p className="mb-1.5 text-xs font-medium text-muted-foreground">Any one of these is enough</p>}
      <ul className="space-y-2">
        {row.items.map((item) => (
          <li key={item.id}>
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="flex flex-wrap items-center gap-2">
                <span className="font-medium text-foreground">{item.name}</span>
                <Badge variant="outline">{item.category.replace('_', ' ')}</Badge>
                {item.evidenceBasis && item.matchStatus !== 'UNVERIFIED' && (
                  <span className="text-xs text-muted-foreground">{BASIS_LABEL[item.evidenceBasis]}</span>
                )}
              </span>
              <span className="flex items-center gap-1.5">
                {item.coveredByAlternative && <span className="text-xs text-muted-foreground">covered by an alternative</span>}
                <Badge variant={STATUS_VARIANT[item.matchStatus]}>{STATUS_LABEL[item.matchStatus]}</Badge>
              </span>
            </div>
            {item.minimumLevel && <p className="mt-0.5 text-xs text-muted-foreground">Minimum: {item.minimumLevel}</p>}
            {item.userEvidence && <p className="mt-0.5 text-xs text-muted-foreground">Your profile: “{item.userEvidence}”</p>}
          </li>
        ))}
      </ul>
    </li>
  )
}

function RequirementList({ title, requirements }: { title: string; requirements: RequirementItem[] }) {
  if (requirements.length === 0) return null
  const rows = toRows(requirements)
  return (
    <div className="space-y-2">
      <h4 className="text-sm font-semibold text-foreground">
        {title} <span className="font-normal text-muted-foreground">({rows.length})</span>
      </h4>
      <ul className="space-y-2">
        {rows.map((row) => (
          <RequirementCard key={row.key} row={row} />
        ))}
      </ul>
    </div>
  )
}

/** The full requirement-by-requirement view. Every requirement appears exactly once. */
export function CompatibilityDetails({ analysis }: { analysis: JobAnalysis }) {
  const mandatory = analysis.requirements.filter((r) => r.importance === 'MANDATORY')
  const other = analysis.requirements.filter((r) => r.importance !== 'MANDATORY')
  return (
    <div className="space-y-4">
      <div className="grid gap-2 sm:grid-cols-3">
        <EligibilityPill label="Experience requirement" status={analysis.experienceEligibility} />
        <EligibilityPill label="Education requirement" status={analysis.educationEligibility} />
        <EligibilityPill label="Language requirement" status={analysis.languageEligibility} />
      </div>
      <RequirementList title="Mandatory requirements" requirements={mandatory} />
      <RequirementList title="Preferred and other requirements" requirements={other} />
      <p className="text-xs text-muted-foreground">
        Coverage {analysis.coverageRate !== null ? `${analysis.coverageRate}%` : '—'} of the technical requirements could be
        checked against your profile. {analysis.disclaimer}
      </p>
    </div>
  )
}
