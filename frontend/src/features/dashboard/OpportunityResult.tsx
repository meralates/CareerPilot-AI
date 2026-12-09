import { AlertTriangle, BookmarkPlus, ClipboardList, FileText, GraduationCap, Users } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { intelligenceApi } from '@/api/intelligence'
import { opportunitiesApi } from '@/api/opportunities'
import type { Opportunity, OpportunityAction } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button, buttonVariants } from '@/components/ui/button'
import { AnalysisResult } from '@/features/job/JobAnalysisSection'
import { ApiError } from '@/lib/apiClient'

const SKILL_CHANGE_LABEL: Record<string, string> = {
  ADD_PROMINENTLY: 'Add prominently',
  MOVE_UP: 'Move up',
  MOVE_DOWN: 'Move down',
}

function priorityVariant(priority: string): 'destructive' | 'warning' | 'outline' {
  return priority === 'HIGH' ? 'destructive' : priority === 'MEDIUM' ? 'warning' : 'outline'
}

function Section({ title, icon, children }: { title: string; icon?: React.ReactNode; children: React.ReactNode }) {
  return (
    <section className="space-y-3 rounded-lg border border-border bg-card p-5">
      <h3 className="flex items-center gap-2 text-base font-semibold text-foreground">
        {icon}
        {title}
      </h3>
      {children}
    </section>
  )
}

/** Unified result of the AI Job Analyzer: compatibility, CV strategy, projects, network, next actions + save actions. */
export function OpportunityResult({ opportunity, onChange }: { opportunity: Opportunity; onChange: (o: Opportunity) => void }) {
  const { job, cvStrategy } = opportunity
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

  const goalSkills = opportunity.compatibility.requirements
    .filter((r) => r.category === 'SKILL' && (r.matchStatus === 'MISSING' || r.matchStatus === 'PARTIAL'))
    .map((r) => r.name)
    .slice(0, 6)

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
            {job.company}
            {job.location ? ` · ${job.location}` : ''}
            {job.workMode ? ` · ${job.workMode.replace('_', ' ')}` : ''}
            {job.seniority ? ` · ${job.seniority}` : ''}
          </p>
          <div className="mt-2 flex flex-wrap gap-2">
            {opportunity.meta.cached && <Badge variant="outline">Reused earlier analysis — no new AI call</Badge>}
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
      {opportunity.warnings.length > 0 && (
        <details className="rounded-md border border-border bg-muted/40 p-3 text-xs text-muted-foreground">
          <summary className="cursor-pointer font-medium">
            <AlertTriangle className="mr-1 inline h-3.5 w-3.5" />
            {opportunity.warnings.length} AI suggestion(s) were filtered out because they were not backed by your data
          </summary>
          <ul className="mt-2 list-disc space-y-1 pl-5">
            {opportunity.warnings.map((w, i) => (
              <li key={i}>{w}</li>
            ))}
          </ul>
        </details>
      )}

      <Section title="Compatibility Assessment">
        {opportunity.assessment && <p className="text-sm text-foreground">{opportunity.assessment}</p>}
        <AnalysisResult analysis={opportunity.compatibility} />
      </Section>

      <Section title="Personalized CV Strategy">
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
        <p className="rounded-md bg-accent p-3 text-sm font-medium text-accent-foreground">
          {cvStrategy.needsTailoredCv && <Badge variant="warning" className="mr-2">Tailored CV recommended</Badge>}
          {cvStrategy.recommendation}
        </p>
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
            {cvStrategy.professionalSummary.rationale && (
              <p className="text-xs text-muted-foreground">{cvStrategy.professionalSummary.rationale}</p>
            )}
          </div>
        )}
        {cvStrategy.technicalSkillsChanges.length > 0 && (
          <div className="space-y-1.5">
            <h4 className="text-sm font-semibold text-foreground">Technical Skills section</h4>
            <ul className="space-y-1 text-sm">
              {cvStrategy.technicalSkillsChanges.map((c) => (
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
      </Section>

      <Section title="Recommended Portfolio Projects">
        {opportunity.projects.length === 0 ? (
          <p className="text-sm text-muted-foreground">None of your saved portfolio projects was a clear fit for this role.</p>
        ) : (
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
        )}
      </Section>

      <Section title="Network Intelligence" icon={<Users className="h-4 w-4 text-primary" />}>
        {opportunity.network.matches.length === 0 ? (
          <p className="text-sm text-muted-foreground">{opportunity.network.note}</p>
        ) : (
          <>
            <ul className="divide-y divide-border">
              {opportunity.network.matches.map((m) => (
                <li key={m.contactId} className="flex flex-wrap items-center justify-between gap-2 py-2 text-sm">
                  <div>
                    <span className="font-medium text-foreground">{m.fullName}</span>
                    <span className="block text-xs text-muted-foreground">
                      {[m.position, m.company].filter(Boolean).join(' · ')}
                      {m.categories.length > 0 ? ` · ${m.categories.join(', ')}` : ''}
                    </span>
                  </div>
                  <div className="flex items-center gap-2">
                    {m.confidence === 'POSSIBLE' && <Badge variant="warning">Possible match</Badge>}
                    <Link to={`/network/${m.contactId}`} className="text-xs font-medium text-primary hover:underline">
                      View Contact
                    </Link>
                  </div>
                </li>
              ))}
            </ul>
            {opportunity.network.reminder && <p className="text-sm text-foreground">{opportunity.network.reminder}</p>}
            {opportunity.network.note && <p className="text-xs text-muted-foreground">{opportunity.network.note}</p>}
          </>
        )}
      </Section>

      <Section title="Recommended Next Actions">
        {opportunity.nextActions.length === 0 ? (
          <p className="text-sm text-muted-foreground">No specific actions were suggested.</p>
        ) : (
          <ol className="space-y-2.5">{opportunity.nextActions.map(renderAction)}</ol>
        )}
        {goalSkills.length > 0 && (
          <div className="flex flex-wrap items-center gap-2 border-t border-border pt-3">
            <span className="text-xs text-muted-foreground">Add a gap skill to your Learning Goals:</span>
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
      </Section>

      <p className="text-xs text-muted-foreground">
        {opportunity.disclaimer} Model {opportunity.meta.modelUsed}
        {opportunity.meta.latencyMs !== null && ` · ${(opportunity.meta.latencyMs / 1000).toFixed(1)}s`}
        {opportunity.meta.inputTokens !== null && ` · ${opportunity.meta.inputTokens + (opportunity.meta.outputTokens ?? 0)} tokens`}
      </p>
    </div>
  )
}
