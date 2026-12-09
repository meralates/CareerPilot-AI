import { Target } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { intelligenceApi } from '@/api/intelligence'
import { roadmapsApi } from '@/api/roadmaps'
import type { CareerRecommendations as Recommendations } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { LoadingState } from '@/components/ui/spinner'
import { ApiError } from '@/lib/apiClient'

/** Personalized career recommendations derived from the user's own past analyses (deterministic, no AI call). */
export function CareerRecommendations({ reloadKey, careerGoal }: { reloadKey: number; careerGoal: string | null }) {
  const navigate = useNavigate()
  const [data, setData] = useState<Recommendations | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState<string | null>(null)
  const [done, setDone] = useState<Record<string, boolean>>({})

  useEffect(() => {
    setError(null)
    intelligenceApi
      .recommendations()
      .then(setData)
      .catch((err) => setError(err instanceof ApiError ? err.message : 'Could not load recommendations.'))
  }, [reloadKey])

  async function addGoal(name: string) {
    setBusy(`goal-${name}`)
    try {
      await intelligenceApi.addLearningGoal(name, 3)
      setDone((d) => ({ ...d, [name]: true }))
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not add the learning goal.')
    } finally {
      setBusy(null)
    }
  }

  async function createRoadmap(name: string, level: number | null) {
    setBusy(`roadmap-${name}`)
    try {
      await roadmapsApi.createManual({
        title: `Learn ${name}`,
        targetRole: careerGoal ?? `${name} proficiency`,
        durationMonths: 3,
        skills: [{ skillName: name, desiredLevel: Math.max(3, (level ?? 0) + 1) }],
      })
      navigate('/development')
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not create the roadmap.')
      setBusy(null)
    }
  }

  return (
    <section className="space-y-4 rounded-lg border border-border bg-card p-5" aria-labelledby="recs-title">
      <h2 id="recs-title" className="flex items-center gap-2 text-base font-semibold text-foreground">
        <Target className="h-4 w-4 text-primary" />
        Personalized Career Recommendations
      </h2>
      {!data && !error && <LoadingState label="Loading recommendations…" />}
      {error && <p role="alert" className="text-sm text-destructive">{error}</p>}
      {data && (
        <>
          <p className="text-xs text-muted-foreground">
            Based on {data.scope.currentAnalyses} current, unique analyzed job posting{data.scope.currentAnalyses === 1 ? '' : 's'}
            {data.scope.totalPostings > data.scope.analyzedPostings
              ? ` (${data.scope.totalPostings - data.scope.analyzedPostings} saved posting(s) not analyzed)`
              : ''}
            . Not a survey of the whole job market.
          </p>
          {data.scope.note && <p className="rounded-md bg-accent p-3 text-sm text-accent-foreground">{data.scope.note}</p>}

          {data.learningPriorities.length > 0 && (
            <div className="space-y-2">
              <h3 className="text-sm font-semibold text-foreground">Recommended learning priorities</h3>
              <ul className="space-y-2">
                {data.learningPriorities.map((p) => (
                  <li key={p.name} className="rounded-md border border-border p-3 text-sm">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="font-medium text-foreground">{p.name}</span>
                      <span className="text-xs text-muted-foreground">
                        {p.userLevel === null ? 'Not rated yet' : `Your level ${p.userLevel}/5`}
                      </span>
                    </div>
                    <p className="mt-1 text-muted-foreground">{p.rationale}</p>
                    <div className="mt-2 flex flex-wrap gap-2">
                      {p.learningGoal || done[p.name] ? (
                        <Badge variant="success">In learning goals</Badge>
                      ) : (
                        <Button size="sm" variant="outline" disabled={busy !== null} onClick={() => addGoal(p.name)}>
                          Add to Learning Goals
                        </Button>
                      )}
                      <Button size="sm" variant="outline" disabled={busy !== null} onClick={() => createRoadmap(p.name, p.userLevel)}>
                        Create {p.name} Roadmap
                      </Button>
                    </div>
                  </li>
                ))}
              </ul>
            </div>
          )}

          {data.frequentSkills.length > 0 && (
            <div className="space-y-1.5">
              <h3 className="text-sm font-semibold text-foreground">Frequently requested skills</h3>
              <ul className="grid gap-x-6 gap-y-1 text-sm sm:grid-cols-2">
                {data.frequentSkills.slice(0, 6).map((s) => (
                  <li key={s.name} className="flex items-center justify-between gap-2">
                    <span className="text-foreground">{s.name}</span>
                    <span className="text-xs text-muted-foreground">
                      {s.jobCount}/{data.scope.currentAnalyses} postings · {s.userLevel === null ? 'unrated' : `level ${s.userLevel}/5`}
                    </span>
                  </li>
                ))}
              </ul>
            </div>
          )}

          {data.frequentlyUnmetMandatory.length > 0 && (
            <div className="space-y-1.5">
              <h3 className="text-sm font-semibold text-foreground">Frequently unmet mandatory requirements</h3>
              <ul className="space-y-1 text-sm">
                {data.frequentlyUnmetMandatory.map((r) => (
                  <li key={`${r.category}-${r.name}`} className="flex items-center justify-between gap-2">
                    <span className="text-foreground">{r.name}</span>
                    <Badge variant="destructive">
                      {r.jobCount} of {r.analyzedJobs}
                    </Badge>
                  </li>
                ))}
              </ul>
            </div>
          )}

          {data.targetRoles.length > 0 && (
            <div className="space-y-1.5">
              <h3 className="text-sm font-semibold text-foreground">Roles you are analyzing</h3>
              <ul className="space-y-1 text-sm">
                {data.targetRoles.map((r) => (
                  <li key={r.title} className="flex items-center justify-between gap-2">
                    <Link to={`/jobs/${r.examples[0]?.jobPostingId}`} className="text-foreground hover:underline">
                      {r.title}
                    </Link>
                    <span className="text-xs text-muted-foreground">
                      {r.jobCount} posting{r.jobCount === 1 ? '' : 's'}
                      {r.averageTechnicalScore !== null ? ` · avg technical score ${r.averageTechnicalScore}` : ''}
                      {r.matchesProfileTarget ? ' · your target' : ''}
                    </span>
                  </li>
                ))}
              </ul>
            </div>
          )}

          {data.scope.currentAnalyses === 0 && (
            <p className="text-sm text-muted-foreground">Analyze a few job postings above and recommendations will appear here.</p>
          )}
        </>
      )}
    </section>
  )
}
