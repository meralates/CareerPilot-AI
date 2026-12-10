import { useEffect, useState } from 'react'
import { intelligenceApi } from '@/api/intelligence'
import { roadmapsApi } from '@/api/roadmaps'
import type { GroupComparison, RoadmapSummary, SkillDemand, SkillGap } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { LoadingState } from '@/components/ui/spinner'
import { useToast } from '@/components/ui/toast'
import { ChartCard } from '@/features/insights/Charts'
import { ApiError } from '@/lib/apiClient'

const CLASS_LABEL: Record<SkillDemand['classification'], string> = {
  MATCHED: 'Matched',
  PARTIAL: 'Partial',
  MISSING: 'Missing',
  UNVERIFIED: 'Unverified',
}
const CLASS_VARIANT = { MATCHED: 'success', PARTIAL: 'warning', MISSING: 'destructive', UNVERIFIED: 'outline' } as const

function Stat({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-lg border border-border bg-card p-4">
      <p className="text-sm text-muted-foreground">{label}</p>
      <p className="mt-1 text-2xl font-semibold text-foreground">{value}</p>
    </div>
  )
}

function Comparison({ title, rows }: { title: string; rows: GroupComparison[] }) {
  return (
    <ChartCard title={title} empty={rows.length === 0 ? 'No data yet' : undefined}>
      <table className="w-full text-sm">
        <thead className="text-left text-xs uppercase text-muted-foreground">
          <tr>
            <th className="py-1">Group</th>
            <th className="py-1">Jobs</th>
            <th className="py-1">Analyzed</th>
            <th className="py-1">Avg. technical score</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((r) => (
            <tr key={r.label} className="border-t border-border">
              <td className="py-1">{r.label}</td>
              <td className="py-1">{r.jobCount}</td>
              <td className="py-1">{r.analyzedCount}</td>
              <td className="py-1">{r.averageTechnicalScore ?? '—'}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </ChartCard>
  )
}

export function MarketSkillGapTab() {
  const { showSuccess, showError } = useToast()
  const [data, setData] = useState<SkillGap | null>(null)
  const [error, setError] = useState('')
  const [roadmaps, setRoadmaps] = useState<RoadmapSummary[]>([])
  const [roadmapId, setRoadmapId] = useState('')

  useEffect(() => {
    intelligenceApi.skillGap().then(setData).catch((e) => setError(e instanceof ApiError ? e.message : 'Failed to load skill gap data.'))
    roadmapsApi
      .list('ACTIVE')
      .then((r) => {
        setRoadmaps(r)
        if (r[0]) setRoadmapId(String(r[0].id))
      })
      .catch(() => undefined)
  }, [])

  async function addGoal(s: SkillDemand) {
    try {
      await intelligenceApi.addLearningGoal(s.name)
      showSuccess(`"${s.name}" added to your learning goals.`)
      setData(await intelligenceApi.skillGap())
    } catch (e) {
      showError(e instanceof ApiError ? e.message : 'Could not add the learning goal.')
    }
  }

  async function addRoadmap(s: SkillDemand) {
    if (!roadmapId) return showError('Create an active roadmap first.')
    try {
      await roadmapsApi.addSkill(Number(roadmapId), { skillName: s.name, desiredLevel: 3 })
      showSuccess(`"${s.name}" added to the roadmap.`)
    } catch (e) {
      showError(e instanceof ApiError ? e.message : 'Could not add the skill to the roadmap.')
    }
  }

  if (error) return <p className="text-sm text-destructive">{error}</p>
  if (!data) return <LoadingState label="Loading skill gap…" />

  const { coverage } = data
  const recurring = data.skills.filter((s) => s.partialCount + s.missingCount >= 2)
  return (
    <div className="space-y-5">
      <div className="rounded-lg border border-border bg-secondary p-3 text-sm text-muted-foreground">
        <p>{coverage.dataSource}</p>
        <p className="mt-1">{data.disclaimer}</p>
        {data.note && <p className="mt-1 font-medium text-warning">{data.note}</p>}
      </div>

      <div className="grid grid-cols-2 gap-3 md:grid-cols-5">
        <Stat label="Analyzed jobs" value={String(coverage.analyzedJobs)} />
        <Stat label="Analyzed, not saved" value={String(coverage.unsavedAnalyzedJobs ?? 0)} />
        <Stat label="Needs re-analysis" value={String(coverage.outdatedJobs)} />
        <Stat label="Saved jobs" value={String(coverage.totalJobs)} />
        <Stat label="Saved, not analyzed" value={String(coverage.notAnalyzedJobs)} />
      </div>

      {data.insufficientData ? (
        <p className="text-sm text-muted-foreground">Analyze a few job postings on the Dashboard to see which skills they ask for.</p>
      ) : (
        <>
          {roadmaps.length > 0 && (
            <div className="flex items-center gap-2 text-sm">
              <label htmlFor="gap-roadmap" className="text-muted-foreground">
                Add missing skills to roadmap:
              </label>
              <select id="gap-roadmap" className="h-9 rounded-md border border-input bg-card px-2" value={roadmapId} onChange={(e) => setRoadmapId(e.target.value)}>
                {roadmaps.map((r) => (
                  <option key={r.id} value={r.id}>
                    {r.title}
                  </option>
                ))}
              </select>
            </div>
          )}

          <ChartCard title="Learning priorities" note="Gaps ranked by how often and how strictly postings require them (mandatory ×3, preferred ×2, other ×1)." empty={data.priorities.length === 0 ? 'No gaps found in the analyzed postings.' : undefined}>
            <ul className="space-y-2">
              {data.priorities.map((s) => (
                <li key={s.name} className="flex flex-wrap items-center justify-between gap-2 text-sm">
                  <span>
                    <span className="font-medium text-foreground">{s.name}</span>{' '}
                    <span className="text-muted-foreground">
                      · {s.occurrenceCount} postings ({Math.round(s.frequencyPercent)}%) · {s.mandatoryCount} mandatory
                      {s.userLevel != null ? ` · your level ${s.userLevel}` : ' · not in your inventory'}
                    </span>
                  </span>
                  <span className="flex gap-1">
                    <Button size="sm" variant="outline" disabled={s.learningGoal} onClick={() => addGoal(s)}>
                      {s.learningGoal ? 'Learning goal' : 'Add to Learning Goal'}
                    </Button>
                    <Button size="sm" variant="outline" onClick={() => addRoadmap(s)}>
                      Add to Roadmap
                    </Button>
                  </span>
                </li>
              ))}
            </ul>
          </ChartCard>

          <ChartCard title="Recurring skill gaps" note="Skills you do not fully cover in at least two analyzed postings." empty={recurring.length === 0 ? 'No gap appears in more than one posting.' : undefined}>
            <ul className="flex flex-wrap gap-2">
              {recurring.map((s) => (
                <li key={s.name}>
                  <Badge variant="warning">
                    {s.name} — gap in {s.partialCount + s.missingCount}/{s.occurrenceCount}
                  </Badge>
                </li>
              ))}
            </ul>
          </ChartCard>

          <ChartCard title="Frequently requested skills" note="Frequency across analyzed postings. An unknown level is shown as unverified, never as zero.">
            <div className="overflow-x-auto">
              <table className="w-full text-sm">
                <thead className="text-left text-xs uppercase text-muted-foreground">
                  <tr>
                    <th className="py-1">Skill</th>
                    <th className="py-1">Postings</th>
                    <th className="py-1">Mandatory</th>
                    <th className="py-1">Preferred</th>
                    <th className="py-1">Your level</th>
                    <th className="py-1">Status</th>
                  </tr>
                </thead>
                <tbody>
                  {data.skills.map((s) => (
                    <tr key={s.name} className="border-t border-border">
                      <td className="py-1 font-medium">{s.name}</td>
                      <td className="py-1">
                        {s.occurrenceCount} ({Math.round(s.frequencyPercent)}%)
                      </td>
                      <td className="py-1">{s.mandatoryCount}</td>
                      <td className="py-1">{s.preferredCount}</td>
                      <td className="py-1">{s.userLevel ?? 'Unknown'}</td>
                      <td className="py-1">
                        <Badge variant={CLASS_VARIANT[s.classification]}>{CLASS_LABEL[s.classification]}</Badge>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </ChartCard>

          <ChartCard title="Role compatibility" empty={!data.targetRole.targetRole ? 'Set a target position in your profile to see this.' : undefined}>
            <p className="text-sm text-foreground">
              {data.targetRole.targetRole}: {data.targetRole.matchingJobs} matching jobs, {data.targetRole.analyzedMatchingJobs} analyzed
              {data.targetRole.averageTechnicalScore != null && ` · average technical score ${data.targetRole.averageTechnicalScore}`}
            </p>
            {data.targetRole.note && <p className="mt-1 text-xs text-muted-foreground">{data.targetRole.note}</p>}
          </ChartCard>
          <div className="grid gap-4 lg:grid-cols-2">
            <Comparison title="By position" rows={data.byPosition} />
            <Comparison title="By seniority" rows={data.bySeniority} />
          </div>
        </>
      )}
    </div>
  )
}
