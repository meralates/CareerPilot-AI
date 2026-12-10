import { AlertTriangle, BookmarkPlus, ClipboardList, FileText, GraduationCap, RefreshCw } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { intelligenceApi } from '@/api/intelligence'
import { opportunitiesApi } from '@/api/opportunities'
import { settingsApi } from '@/api/settings'
import type { ApplicationRecommendation, Opportunity, OpportunityAction } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button, buttonVariants } from '@/components/ui/button'
import { CollapsibleSection } from '@/features/dashboard/CollapsibleSection'
import { CompatibilityDetails } from '@/features/dashboard/CompatibilityDetails'
import { ApiError } from '@/lib/apiClient'

const SKILL_CHANGE_LABEL: Record<string, string> = {
  ADD_PROMINENTLY: 'Add prominently',
  MOVE_UP: 'Move up',
  MOVE_DOWN: 'Move down',
}

function priorityVariant(priority: string): 'destructive' | 'warning' | 'outline' {
  return priority === 'HIGH' ? 'destructive' : priority === 'MEDIUM' ? 'warning' : 'outline'
}

const RECOMMENDATION_VARIANT: Record<ApplicationRecommendation, 'success' | 'default' | 'warning' | 'destructive'> = {
  STRONG_MATCH: 'success',
  CONSIDER_APPLYING: 'default',
  REVIEW_REQUIREMENTS: 'warning',
  LOW_PRIORITY: 'destructive',
}

function SummaryHeading({ children }: { children: React.ReactNode }) {
  return <h4 className="text-xs font-semibold uppercase text-muted-foreground">{children}</h4>
}

/** Mandatory requirements not (fully) covered; an unsatisfied "A or B" choice is listed once. */
function unmetMandatory(requirements: Opportunity['compatibility']['requirements']) {
  const rows = new Map<string, { names: string[]; partial: boolean }>()
  for (const r of requirements) {
    if (r.importance !== 'MANDATORY' || r.coveredByAlternative) continue
    if (r.matchStatus !== 'MISSING' && r.matchStatus !== 'PARTIAL') continue
    const key = r.alternativeGroup ?? `r-${r.id}`
    const row = rows.get(key) ?? { names: [], partial: false }
    row.names.push(r.name)
    row.partial ||= r.matchStatus === 'PARTIAL'
    rows.set(key, row)
  }
  return [...rows.entries()].map(([key, row]) => ({ key, label: row.names.join(' or '), partial: row.partial }))
}

/** Unified result of the AI Job Analyzer: compatibility, CV strategy, projects, network, next actions + save actions. */
export function OpportunityResult({
  opportunity,
  onChange,
  onReanalyze,
}: {
  opportunity: Opportunity
  onChange: (o: Opportunity) => void
  onReanalyze?: () => void
}) {
  const { job, cvStrategy, decision } = opportunity
  // Settings → "Analysis detail": Detailed opens the existing detail sections; no extra AI call.
  const [detailed, setDetailed] = useState(false)
  useEffect(() => {
    settingsApi
      .getAi()
      .then((s) => setDetailed(s.analysisDetail === 'DETAILED'))
      .catch(() => undefined)
  }, [])
  const [busy, setBusy] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [goals, setGoals] = useState<Record<string, 'done' | 'saving'>>({})

  async function run(key: string, action: () => Promise<void>) {
    setBusy(key)
    setError(null)
    try {
      await action()
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'That action failed. Please try again.')
    } finally {
      setBusy(null)
    }
  }

  const save = () =>
    run('save', async () => {
      await opportunitiesApi.save(job.id)
      onChange({ ...opportunity, saved: true })
      setNotice('Saved to Job Management. No application was created.')
    })
  const track = () =>
    run('track', async () => {
      await opportunitiesApi.track(job.id)
      onChange({ ...opportunity, saved: true, tracked: true })
      setNotice('Now tracked with status "Saved" — it is not marked as applied.')
    })

  async function addGoal(skill: string) {
    setGoals((g) => ({ ...g, [skill]: 'saving' }))
    try {
      await intelligenceApi.addLearningGoal(skill, 3)
      setGoals((g) => ({ ...g, [skill]: 'done' }))
    } catch (err) {
      setGoals((g) => {
        const { [skill]: _removed, ...rest } = g
        return rest
      })
      setError(err instanceof ApiError ? err.message : 'Could not add the learning goal.')
    }
  }

  // Alternatives already satisfied by another option ("Docker or Kubernetes") are never offered as learning goals.
  const goalSkills = opportunity.compatibility.requirements
    .filter((r) => r.category === 'SKILL' && (r.matchStatus === 'MISSING' || r.matchStatus === 'PARTIAL') && !r.coveredByAlternative)
    .map((r) => r.name)
    .slice(0, 6)

  const unmet = unmetMandatory(opportunity.compatibility.requirements)
  const topSkillChanges = cvStrategy.technicalSkillsChanges.slice(0, 3)
  const otherSkillChanges = cvStrategy.technicalSkillsChanges.slice(3)

  function renderAction(action: OpportunityAction, index: number) {
    return (
      <li key={index} className="flex flex-wrap items-start justify-between gap-2 text-sm">
        <div className="flex min-w-0 flex-1 items-start gap-2">
          <Badge variant={priorityVariant(action.priority)}>{action.priority}</Badge>
          <span className="text-foreground">{action.text}</span>
        </div>
        {action.type === 'CONTACT_NETWORK' && action.contactId && (
          <Link to={`/network/${action.contactId}`} className="text-xs font-medium text-primary hover:underline">
            View Contact
          </Link>
        )}
        {(action.type === 'ADD_LEARNING_GOAL' || action.type === 'STUDY_SKILL') && action.skill && (
          action.alreadyLearningGoal || goals[action.skill] === 'done' ? (
            <Badge variant="success">In learning goals</Badge>
          ) : (
            <Button size="sm" variant="outline" disabled={goals[action.skill] === 'saving'} onClick={() => addGoal(action.skill as string)}>
              Add {action.skill} to Learning Goals
            </Button>
          )
        )}
      </li>
    )
  }

  return (
    <div className="space-y-5" data-testid="opportunity-result">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h2 className="text-xl font-semibold text-foreground">{job.position}</h2>
          <p className="text-sm text-muted-foreground">
            <span className="font-medium text-foreground">{job.company}</span>
            {job.location ? ` · ${job.location}` : ''}
            {job.workMode ? ` · ${job.workMode.replace('_', ' ')}` : ''}
            {job.seniority ? ` · ${job.seniority}` : ''}
          </p>
          <div className="mt-2 flex flex-wrap gap-2">
            {!opportunity.saved && <Badge variant="outline">Analyzed only · not saved</Badge>}
            {opportunity.saved && <Badge variant="success">Saved</Badge>}
            {opportunity.tracked && <Badge variant="success">Tracked (not applied)</Badge>}
          </div>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button size="sm" onClick={save} disabled={opportunity.saved || busy !== null}>
            <BookmarkPlus className="h-4 w-4" />
            Save Opportunity
          </Button>
          <Button size="sm" variant="outline" onClick={track} disabled={opportunity.tracked || busy !== null}>
            <ClipboardList className="h-4 w-4" />
            Track Application
          </Button>
          <Link to={`/jobs/${job.id}`} className={buttonVariants({ variant: 'outline', size: 'sm' })}>
            <FileText className="h-4 w-4" />
            Optimize CV
          </Link>
          <Link to={`/jobs/${job.id}`} className={buttonVariants({ variant: 'outline', size: 'sm' })}>
            <GraduationCap className="h-4 w-4" />
            Prepare for Interview
          </Link>
        </div>
      </div>

      {notice && <p role="status" className="rounded-md bg-accent p-3 text-sm text-accent-foreground">{notice}</p>}
      {error && <p role="alert" className="rounded-md border border-destructive/30 bg-destructive/5 p-3 text-sm text-destructive">{error}</p>}

      {opportunity.meta.rulesOutdated && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-md border border-warning/30 bg-warning/10 p-3 text-sm text-warning">
          <p className="flex items-start gap-2">
            <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
            This analysis was created with earlier analysis rules and is kept as it was. Re-analyze it to use the current rules and your current profile.
          </p>
          {onReanalyze && (
            <Button size="sm" variant="outline" onClick={onReanalyze}>
              <RefreshCw className="h-4 w-4" />
              Re-analyze with current profile
            </Button>
          )}
        </div>
      )}

      {/* ------------------------------------------------------------- compact decision summary */}
      <section className="space-y-4 rounded-lg border border-border bg-card p-5" data-testid="decision-summary" aria-label="Decision summary">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-3">
            <Badge variant={RECOMMENDATION_VARIANT[decision.recommendation]} className="px-3 py-1 text-sm">
              {decision.label}
            </Badge>
            <span className="text-sm text-muted-foreground">Application recommendation</span>
          </div>
          <div className="flex items-center gap-5 text-sm">
            <div>
              <p className="text-xs uppercase text-muted-foreground">Technical Match Score</p>
              <p className="text-2xl font-semibold text-foreground">
                {opportunity.compatibility.technicalScore !== null ? `${opportunity.compatibility.technicalScore}%` : '—'}
              </p>
            </div>
            <div>
              <p className="text-xs uppercase text-muted-foreground">Mandatory requirements</p>
              <p className="text-2xl font-semibold text-foreground" aria-label="Mandatory requirement status">
                {decision.mandatory.met}/{decision.mandatory.total}
                <span className="ml-1 text-xs font-normal text-muted-foreground">met</span>
              </p>
              {(decision.mandatory.partial > 0 || decision.mandatory.missing > 0) && (
                <p className="text-xs text-muted-foreground">
                  {decision.mandatory.partial > 0 && `${decision.mandatory.partial} partial`}
                  {decision.mandatory.partial > 0 && decision.mandatory.missing > 0 && ' · '}
                  {decision.mandatory.missing > 0 && `${decision.mandatory.missing} missing`}
                </p>
              )}
            </div>
          </div>
        </div>

        <p className="text-sm text-foreground">{opportunity.assessment ?? decision.reason}</p>

        <div className="space-y-1.5">
          <SummaryHeading>Unmet mandatory requirements</SummaryHeading>
          {unmet.length === 0 ? (
            <p className="text-sm text-muted-foreground">None found.</p>
          ) : (
            <ul className="flex flex-wrap gap-1.5">
              {unmet.map((u) => (
                <li key={u.key}>
                  <Badge variant={u.partial ? 'warning' : 'destructive'}>
                    {u.label}
                    {u.partial ? ' (partial)' : ''}
                  </Badge>
                </li>
              ))}
            </ul>
          )}
        </div>

        <div className="space-y-2 border-t border-border pt-3">
          <SummaryHeading>Priority actions</SummaryHeading>
          {opportunity.nextActions.length === 0 ? (
            <p className="text-sm text-muted-foreground">No specific actions were suggested.</p>
          ) : (
            <ol className="space-y-2.5">{opportunity.nextActions.slice(0, 3).map(renderAction)}</ol>
          )}
        </div>

        <div className="grid gap-4 border-t border-border pt-3 text-sm md:grid-cols-3">
          <div className="space-y-1.5">
            <SummaryHeading>CV suggestions</SummaryHeading>
            {cvStrategy.needsTailoredCv && <Badge variant="warning">Tailored CV recommended</Badge>}
            <p className="text-foreground">{cvStrategy.recommendation}</p>
            {topSkillChanges.length > 0 && (
              <ul className="space-y-0.5 text-muted-foreground">
                {topSkillChanges.map((c) => (
                  <li key={`${c.action}-${c.skill}`}>
                    {SKILL_CHANGE_LABEL[c.action] ?? c.action}: <span className="font-medium text-foreground">{c.skill}</span>
                  </li>
                ))}
              </ul>
            )}
          </div>
          <div className="space-y-1.5">
            <SummaryHeading>Projects to highlight</SummaryHeading>
            {opportunity.projects.length === 0 ? (
              <p className="text-muted-foreground">No clear fit among your saved projects.</p>
            ) : (
              <ul className="space-y-0.5 text-foreground">
                {opportunity.projects.map((p) => (
                  <li key={p.projectId}>{p.name}</li>
                ))}
              </ul>
            )}
          </div>
          <div className="space-y-1.5">
            <SummaryHeading>Saved connections here</SummaryHeading>
            {opportunity.network.matches.length === 0 ? (
              <p className="text-muted-foreground">{opportunity.network.note ?? 'No saved connection at this company.'}</p>
            ) : (
              <>
                <ul className="space-y-1">
                  {opportunity.network.matches.map((m) => (
                    <li key={m.contactId}>
                      <Link to={`/network/${m.contactId}`} className="font-medium text-primary hover:underline">
                        {m.fullName}
                      </Link>
                      {m.confidence === 'POSSIBLE' && <Badge variant="warning" className="ml-1.5">Possible match</Badge>}
                      <span className="block text-xs text-muted-foreground">
                        {[m.position, m.company, ...m.categories].filter(Boolean).join(' · ')}
                      </span>
                    </li>
                  ))}
                </ul>
                {opportunity.network.reminder && <p className="text-xs text-muted-foreground">{opportunity.network.reminder}</p>}
                {opportunity.network.note && <p className="text-xs text-muted-foreground">{opportunity.network.note}</p>}
              </>
            )}
          </div>
        </div>
        <p className="text-xs text-muted-foreground">
          An application priority based on your profile and the posting requirements. It is not a hiring prediction and does not
          guarantee an interview, offer or referral.
        </p>
      </section>

      {/* ------------------------------------------------------------- expandable details */}
      <CollapsibleSection key={`Detailed Compatibility Analysis-${detailed}`} defaultOpen={detailed} title="Detailed Compatibility Analysis" hint={`${opportunity.compatibility.requirements.length} requirements`}>
        <CompatibilityDetails analysis={opportunity.compatibility} />
      </CollapsibleSection>

      <CollapsibleSection key={`Personalized CV Strategy-${detailed}`} defaultOpen={detailed} title="Personalized CV Strategy">
        <div className="grid gap-3 sm:grid-cols-2">
          <div className="rounded-md bg-muted/40 p-3 text-sm">
            <p className="text-xs font-medium uppercase text-muted-foreground">Your CV currently emphasises</p>
            <p className="mt-1 text-foreground">{cvStrategy.currentCvFocus ?? 'Not determined'}</p>
          </div>
          <div className="rounded-md bg-muted/40 p-3 text-sm">
            <p className="text-xs font-medium uppercase text-muted-foreground">This role emphasises</p>
            <p className="mt-1 text-foreground">{cvStrategy.targetFocus ?? 'Not determined'}</p>
          </div>
        </div>
        {cvStrategy.experiencesToHighlight.length > 0 && (
          <div className="space-y-1.5">
            <h4 className="text-sm font-semibold text-foreground">Experience to highlight</h4>
            <ul className="space-y-1.5 text-sm">
              {cvStrategy.experiencesToHighlight.map((e) => (
                <li key={e.title} className="rounded-md border border-border p-2.5">
                  <span className="font-medium text-foreground">{e.title}</span>
                  {e.reason && <span className="text-muted-foreground"> — {e.reason}</span>}
                  <p className="mt-0.5 text-xs text-muted-foreground">From your CV: “{e.evidence}”</p>
                </li>
              ))}
            </ul>
          </div>
        )}
        {cvStrategy.professionalSummary && (
          <div className="space-y-1.5">
            <h4 className="text-sm font-semibold text-foreground">Professional Summary</h4>
            {cvStrategy.professionalSummary.current && (
              <p className="text-xs text-muted-foreground">Current: “{cvStrategy.professionalSummary.current}”</p>
            )}
            <p className="rounded-md border border-border p-2.5 text-sm text-foreground">
              Suggested: “{cvStrategy.professionalSummary.suggested}”
            </p>
            {cvStrategy.professionalSummary.evidence && (
              <p className="text-xs text-muted-foreground">Based on: “{cvStrategy.professionalSummary.evidence}”</p>
            )}
            {cvStrategy.professionalSummary.rationale && (
              <p className="text-xs text-muted-foreground">{cvStrategy.professionalSummary.rationale}</p>
            )}
          </div>
        )}
        {otherSkillChanges.length > 0 && (
          <div className="space-y-1.5">
            <h4 className="text-sm font-semibold text-foreground">More Technical Skills changes</h4>
            <ul className="space-y-1 text-sm">
              {otherSkillChanges.map((c) => (
                <li key={`${c.action}-${c.skill}`}>
                  <Badge variant="outline" className="mr-2">{SKILL_CHANGE_LABEL[c.action] ?? c.action}</Badge>
                  <span className="font-medium text-foreground">{c.skill}</span>
                  {c.rationale && <span className="text-muted-foreground"> — {c.rationale}</span>}
                </li>
              ))}
            </ul>
          </div>
        )}
        {cvStrategy.wordingExamples.length > 0 && (
          <div className="space-y-1.5">
            <h4 className="text-sm font-semibold text-foreground">Wording examples</h4>
            {cvStrategy.wordingExamples.map((w) => (
              <div key={w.current} className="rounded-md border border-border p-2.5 text-sm">
                <p className="text-muted-foreground line-through decoration-muted-foreground/40">{w.current}</p>
                <p className="text-foreground">{w.suggested}</p>
                {w.rationale && <p className="mt-0.5 text-xs text-muted-foreground">{w.rationale}</p>}
              </div>
            ))}
          </div>
        )}
        <p className="text-xs text-muted-foreground">Your Master CV is never changed automatically.</p>
      </CollapsibleSection>

      {opportunity.projects.length > 0 && (
        <CollapsibleSection key={`Project Details-${detailed}`} defaultOpen={detailed} title="Project Details" hint={`${opportunity.projects.length}`}>
          <ul className="space-y-3">
            {opportunity.projects.map((p) => (
              <li key={p.projectId} className="rounded-md border border-border p-3 text-sm">
                <p className="font-medium text-foreground">{p.name}</p>
                {p.relevance && <p className="mt-0.5 text-muted-foreground">{p.relevance}</p>}
                {p.technologies.length > 0 && (
                  <div className="mt-2 flex flex-wrap gap-1.5">
                    {p.technologies.map((t) => (
                      <Badge key={t} variant="default">{t}</Badge>
                    ))}
                  </div>
                )}
                {p.contributionsToEmphasize.length > 0 && (
                  <ul className="mt-2 list-disc space-y-0.5 pl-5 text-xs text-muted-foreground">
                    {p.contributionsToEmphasize.map((c) => (
                      <li key={c}>{c}</li>
                    ))}
                  </ul>
                )}
              </li>
            ))}
          </ul>
        </CollapsibleSection>
      )}

      <CollapsibleSection key={`Learning Recommendations-${detailed}`} defaultOpen={detailed} title="Learning Recommendations" hint={goalSkills.length === 0 ? 'no open gaps' : `${goalSkills.length} gap(s)`}>
        {goalSkills.length === 0 ? (
          <p className="text-sm text-muted-foreground">Every skill requirement of this posting is covered or has an alternative you already meet.</p>
        ) : (
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-xs text-muted-foreground">Add a gap skill from this posting to your Learning Goals:</span>
            {goalSkills.map((skill) =>
              goals[skill] === 'done' ? (
                <Badge key={skill} variant="success">{skill} added</Badge>
              ) : (
                <Button key={skill} size="sm" variant="outline" disabled={goals[skill] === 'saving'} onClick={() => addGoal(skill)}>
                  + {skill}
                </Button>
              ),
            )}
          </div>
        )}
        {opportunity.nextActions.length > 3 && (
          <div className="space-y-2 border-t border-border pt-3">
            <h4 className="text-xs font-semibold uppercase text-muted-foreground">More recommended actions</h4>
            <ol className="space-y-2.5">{opportunity.nextActions.slice(3).map(renderAction)}</ol>
          </div>
        )}
      </CollapsibleSection>

      <CollapsibleSection title="Analysis Details">
        <dl className="grid gap-x-6 gap-y-1 text-xs text-muted-foreground sm:grid-cols-2">
          <div><dt className="inline font-medium">Model: </dt><dd className="inline">{opportunity.meta.modelUsed}</dd></div>
          <div><dt className="inline font-medium">Analysis rules: </dt><dd className="inline">{opportunity.meta.promptVersion}</dd></div>
          <div>
            <dt className="inline font-medium">Tokens: </dt>
            <dd className="inline">
              {opportunity.meta.inputTokens !== null ? opportunity.meta.inputTokens + (opportunity.meta.outputTokens ?? 0) : '—'}
            </dd>
          </div>
          <div>
            <dt className="inline font-medium">Duration: </dt>
            <dd className="inline">{opportunity.meta.latencyMs !== null ? `${(opportunity.meta.latencyMs / 1000).toFixed(1)}s` : 'reused earlier analysis'}</dd>
          </div>
          <div><dt className="inline font-medium">Analyzed: </dt><dd className="inline">{new Date(opportunity.meta.analyzedAt).toLocaleString()}</dd></div>
        </dl>
        {opportunity.meta.cached && <p className="text-xs text-muted-foreground">Reused the saved analysis — no new AI call.</p>}
        {opportunity.warnings.length > 0 && (
          <div className="text-xs text-muted-foreground">
            <p className="font-medium">
              {opportunity.warnings.length} suggestion(s) were corrected or removed because your data did not back them
            </p>
            <ul className="mt-1 list-disc space-y-1 pl-5">
              {opportunity.warnings.map((w, i) => (
                <li key={i}>{w}</li>
              ))}
            </ul>
          </div>
        )}
      </CollapsibleSection>
    </div>
  )
}
