import { AlertTriangle, Sparkles } from 'lucide-react'
import { useEffect, useState } from 'react'
import { cvParseApi } from '@/api/cvParse'
import type {
  ApplyParseRequest,
  CertificateInput,
  CvCertificationItem,
  CvEducationItem,
  CvProjectItem,
  CvSkillItem,
  CvWorkExperienceItem,
  EducationInput,
  LanguageInput,
  ProjectInput,
  Resume,
  ResumeParseResult,
  SkillInput,
  WorkExperienceInput,
} from '@/api/types'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { LoadingState } from '@/components/ui/spinner'
import { useToast } from '@/components/ui/toast'
import { ApiError } from '@/lib/apiClient'

interface Row<T> {
  included: boolean
  data: T
}

interface CvParseDialogProps {
  resume: Resume
  open: boolean
  onOpenChange: (open: boolean) => void
}

type Stage = 'loading' | 'error' | 'preview'

function toRows<TItem, TInput>(items: TItem[], map: (item: TItem) => TInput): Row<TInput>[] {
  return items.map((item) => ({ included: true, data: map(item) }))
}

function toEducationInput(item: CvEducationItem): EducationInput {
  return {
    institution: item.institution,
    degree: item.degree,
    fieldOfStudy: item.fieldOfStudy,
    startDate: item.startDate,
    endDate: item.endDate,
    description: item.description,
  }
}

function toWorkInput(item: CvWorkExperienceItem): WorkExperienceInput {
  return {
    company: item.company,
    title: item.title,
    employmentType: item.employmentType,
    startDate: item.startDate,
    endDate: item.endDate,
    current: item.current,
    description: item.description,
  }
}

function toCertificateInput(item: CvCertificationItem): CertificateInput {
  return {
    name: item.name,
    issuingOrganization: item.issuingOrganization,
    issueDate: item.issueDate,
    expiryDate: item.expiryDate,
    credentialUrl: null,
  }
}

function toSkillInput(item: CvSkillItem): SkillInput {
  return {
    name: item.name,
    category: item.category,
    currentLevel: 1,
    targetLevel: 3,
    learningStatus: 'NOT_STARTED',
    notes: item.evidence,
    learningGoal: null,
    targetDate: null,
    resources: [],
  }
}

function toProjectInput(item: CvProjectItem): ProjectInput {
  return {
    name: item.name,
    description: item.description,
    status: 'COMPLETED',
    techStack: item.techStack,
    architectureNotes: null,
    responsibilities: null,
    challenges: null,
    evidenceUrl: null,
    demoUrl: null,
    relatedSkillIds: [],
  }
}

function toLanguageInput(name: string, proficiency: string | null): LanguageInput {
  return { name, proficiency: (proficiency as LanguageInput['proficiency']) ?? 'CONVERSATIONAL' }
}

function mapErrorToMessage(err: unknown): string {
  if (err instanceof ApiError) {
    if (err.status === 503) {
      return 'AI is not configured yet. Set OPENROUTER_API_KEY and OPENROUTER_MODEL on the backend to enable this feature.'
    }
    if (err.status === 429) {
      return 'Too many AI requests right now. Please wait a moment and try again.'
    }
    if (err.status === 504) {
      return 'The AI request timed out. Please try again.'
    }
    if (err.status === 502) {
      return 'The AI response could not be processed. Please try again.'
    }
    return err.message
  }
  return 'Something went wrong while parsing this resume.'
}

export default function CvParseDialog({ resume, open, onOpenChange }: CvParseDialogProps) {
  const { showSuccess, showError } = useToast()
  const [stage, setStage] = useState<Stage>('loading')
  const [errorMessage, setErrorMessage] = useState('')
  const [result, setResult] = useState<ResumeParseResult | null>(null)
  const [isApplying, setIsApplying] = useState(false)

  const [educationRows, setEducationRows] = useState<Row<EducationInput>[]>([])
  const [workRows, setWorkRows] = useState<Row<WorkExperienceInput>[]>([])
  const [internshipRows, setInternshipRows] = useState<Row<WorkExperienceInput>[]>([])
  const [skillRows, setSkillRows] = useState<Row<SkillInput>[]>([])
  const [projectRows, setProjectRows] = useState<Row<ProjectInput>[]>([])
  const [certificateRows, setCertificateRows] = useState<Row<CertificateInput>[]>([])
  const [languageRows, setLanguageRows] = useState<Row<LanguageInput>[]>([])

  useEffect(() => {
    if (open) {
      runParse(false)
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open, resume.id])

  async function runParse(force: boolean) {
    setStage('loading')
    try {
      const parsed = await cvParseApi.parse(resume.id, force)
      setResult(parsed)
      const data = parsed.extractedData
      setEducationRows(toRows(data?.education ?? [], toEducationInput))
      setWorkRows(toRows(data?.workExperience ?? [], toWorkInput))
      setInternshipRows(toRows(data?.internships ?? [], toWorkInput))
      setSkillRows(toRows(data?.technicalSkills ?? [], toSkillInput))
      setProjectRows(toRows(data?.projects ?? [], toProjectInput))
      setCertificateRows(toRows(data?.certifications ?? [], toCertificateInput))
      setLanguageRows(
        toRows(data?.languages ?? [], (item) => toLanguageInput(item.name, item.proficiency)),
      )
      setStage('preview')
    } catch (err) {
      setErrorMessage(mapErrorToMessage(err))
      setStage('error')
    }
  }

  function updateRow<T>(setRows: (updater: (rows: Row<T>[]) => Row<T>[]) => void, index: number, patch: Partial<T>) {
    setRows((rows) => rows.map((row, i) => (i === index ? { ...row, data: { ...row.data, ...patch } } : row)))
  }

  function toggleRow<T>(setRows: (updater: (rows: Row<T>[]) => Row<T>[]) => void, index: number) {
    setRows((rows) => rows.map((row, i) => (i === index ? { ...row, included: !row.included } : row)))
  }

  async function handleApply() {
    if (!result) return
    setIsApplying(true)
    try {
      const payload: ApplyParseRequest = {
        education: educationRows.filter((r) => r.included).map((r) => r.data),
        workExperience: [...workRows, ...internshipRows].filter((r) => r.included).map((r) => r.data),
        certificates: certificateRows.filter((r) => r.included).map((r) => r.data),
        skills: skillRows.filter((r) => r.included).map((r) => r.data),
        projects: projectRows.filter((r) => r.included).map((r) => r.data),
        languages: languageRows.filter((r) => r.included).map((r) => r.data),
      }
      const applied = await cvParseApi.apply(resume.id, result.id, payload)
      const total =
        applied.educationCreated +
        applied.workExperienceCreated +
        applied.certificatesCreated +
        applied.skillsCreated +
        applied.projectsCreated +
        applied.languagesCreated
      showSuccess(total > 0 ? `${total} item(s) added to your profile.` : 'No items were selected to add.')
      onOpenChange(false)
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not add the selected items to your profile.')
    } finally {
      setIsApplying(false)
    }
  }

  const hasAnySuggestions =
    educationRows.length > 0 ||
    workRows.length > 0 ||
    internshipRows.length > 0 ||
    skillRows.length > 0 ||
    projectRows.length > 0 ||
    certificateRows.length > 0 ||
    languageRows.length > 0

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-w-3xl">
        <DialogHeader>
          <DialogTitle className="flex items-center gap-2">
            <Sparkles className="h-5 w-5 text-primary" />
            Parse CV with AI
          </DialogTitle>
        </DialogHeader>

        {stage === 'loading' && <LoadingState label="Asking AI to read this CV…" />}

        {stage === 'error' && (
          <div className="space-y-4">
            <div className="flex items-start gap-3 rounded-lg border border-border bg-accent p-4 text-accent-foreground">
              <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0" />
              <p className="text-sm">{errorMessage}</p>
            </div>
            <DialogFooter>
              <Button variant="outline" onClick={() => onOpenChange(false)}>
                Close
              </Button>
              <Button onClick={() => runParse(false)}>Try again</Button>
            </DialogFooter>
          </div>
        )}

        {stage === 'preview' && (
          <div className="space-y-6">
            <p className="text-sm text-muted-foreground">
              Review and edit what the AI found below. Uncheck anything you don't want, then add the rest to your
              profile. Nothing is saved until you click "Add approved items".
            </p>

            <Section title="Education" count={educationRows.length}>
              {educationRows.map((row, i) => (
                <div key={i} className="flex items-start gap-3 rounded-lg border border-border bg-card p-3">
                  <input
                    type="checkbox"
                    className="mt-2 h-4 w-4 accent-primary"
                    checked={row.included}
                    onChange={() => toggleRow(setEducationRows, i)}
                  />
                  <div className="grid flex-1 gap-2 sm:grid-cols-2">
                    <Input
                      value={row.data.institution}
                      placeholder="Institution"
                      onChange={(e) => updateRow(setEducationRows, i, { institution: e.target.value })}
                    />
                    <Input
                      value={row.data.degree ?? ''}
                      placeholder="Degree"
                      onChange={(e) => updateRow(setEducationRows, i, { degree: e.target.value })}
                    />
                  </div>
                </div>
              ))}
            </Section>

            <Section title="Work Experience" count={workRows.length}>
              {workRows.map((row, i) => (
                <WorkRow key={i} row={row} onToggle={() => toggleRow(setWorkRows, i)} onUpdate={(patch) => updateRow(setWorkRows, i, patch)} />
              ))}
            </Section>

            <Section title="Internships" count={internshipRows.length}>
              {internshipRows.map((row, i) => (
                <WorkRow
                  key={i}
                  row={row}
                  onToggle={() => toggleRow(setInternshipRows, i)}
                  onUpdate={(patch) => updateRow(setInternshipRows, i, patch)}
                />
              ))}
            </Section>

            <Section title="Technical Skills" count={skillRows.length}>
              {skillRows.length > 0 && (
                <p className="rounded-md bg-accent px-3 py-2 text-xs text-accent-foreground">
                  AI never suggests a skill level — please set current/target level after adding (defaults to 1/3).
                </p>
              )}
              <div className="flex flex-wrap gap-2">
                {skillRows.map((row, i) => (
                  <label
                    key={i}
                    className="flex items-center gap-2 rounded-md border border-border bg-card px-3 py-1.5 text-sm"
                  >
                    <input
                      type="checkbox"
                      className="h-4 w-4 accent-primary"
                      checked={row.included}
                      onChange={() => toggleRow(setSkillRows, i)}
                    />
                    {row.data.name}
                  </label>
                ))}
              </div>
            </Section>

            <Section title="Projects" count={projectRows.length}>
              {projectRows.map((row, i) => (
                <div key={i} className="flex items-start gap-3 rounded-lg border border-border bg-card p-3">
                  <input
                    type="checkbox"
                    className="mt-2 h-4 w-4 accent-primary"
                    checked={row.included}
                    onChange={() => toggleRow(setProjectRows, i)}
                  />
                  <div className="grid flex-1 gap-2 sm:grid-cols-2">
                    <Input
                      value={row.data.name}
                      placeholder="Project name"
                      onChange={(e) => updateRow(setProjectRows, i, { name: e.target.value })}
                    />
                    <Input
                      value={row.data.techStack ?? ''}
                      placeholder="Tech stack"
                      onChange={(e) => updateRow(setProjectRows, i, { techStack: e.target.value })}
                    />
                  </div>
                </div>
              ))}
            </Section>

            <Section title="Certifications" count={certificateRows.length}>
              {certificateRows.map((row, i) => (
                <div key={i} className="flex items-start gap-3 rounded-lg border border-border bg-card p-3">
                  <input
                    type="checkbox"
                    className="mt-2 h-4 w-4 accent-primary"
                    checked={row.included}
                    onChange={() => toggleRow(setCertificateRows, i)}
                  />
                  <div className="grid flex-1 gap-2 sm:grid-cols-2">
                    <Input
                      value={row.data.name}
                      placeholder="Certificate name"
                      onChange={(e) => updateRow(setCertificateRows, i, { name: e.target.value })}
                    />
                    <Input
                      value={row.data.issuingOrganization ?? ''}
                      placeholder="Issuing organization"
                      onChange={(e) => updateRow(setCertificateRows, i, { issuingOrganization: e.target.value })}
                    />
                  </div>
                </div>
              ))}
            </Section>

            <Section title="Languages" count={languageRows.length}>
              {languageRows.map((row, i) => (
                <div key={i} className="flex items-center gap-3 rounded-lg border border-border bg-card p-3">
                  <input
                    type="checkbox"
                    className="h-4 w-4 accent-primary"
                    checked={row.included}
                    onChange={() => toggleRow(setLanguageRows, i)}
                  />
                  <Input
                    className="flex-1"
                    value={row.data.name}
                    placeholder="Language"
                    onChange={(e) => updateRow(setLanguageRows, i, { name: e.target.value })}
                  />
                </div>
              ))}
            </Section>

            {!hasAnySuggestions && (
              <p className="text-sm text-muted-foreground">
                The AI didn't find anything structured to suggest from this CV's text.
              </p>
            )}

            <DialogFooter>
              <Button variant="outline" onClick={() => onOpenChange(false)}>
                Cancel
              </Button>
              <Button variant="outline" onClick={() => runParse(true)}>
                Parse again
              </Button>
              <Button onClick={handleApply} disabled={isApplying || !hasAnySuggestions}>
                {isApplying ? 'Adding…' : 'Add approved items'}
              </Button>
            </DialogFooter>
          </div>
        )}
      </DialogContent>
    </Dialog>
  )
}

function Section({ title, count, children }: { title: string; count: number; children: React.ReactNode }) {
  if (count === 0) return null
  return (
    <div className="space-y-2">
      <h3 className="text-sm font-semibold text-foreground">
        {title} <span className="text-muted-foreground">({count})</span>
      </h3>
      <div className="space-y-2">{children}</div>
    </div>
  )
}

function WorkRow({
  row,
  onToggle,
  onUpdate,
}: {
  row: Row<WorkExperienceInput>
  onToggle: () => void
  onUpdate: (patch: Partial<WorkExperienceInput>) => void
}) {
  return (
    <div className="flex items-start gap-3 rounded-lg border border-border bg-card p-3">
      <input type="checkbox" className="mt-2 h-4 w-4 accent-primary" checked={row.included} onChange={onToggle} />
      <div className="grid flex-1 gap-2 sm:grid-cols-2">
        <Input value={row.data.company} placeholder="Company" onChange={(e) => onUpdate({ company: e.target.value })} />
        <Input value={row.data.title} placeholder="Title" onChange={(e) => onUpdate({ title: e.target.value })} />
      </div>
    </div>
  )
}
