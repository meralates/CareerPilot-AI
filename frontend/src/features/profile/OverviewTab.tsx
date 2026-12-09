import { Camera, Download, ExternalLink, Mail, MapPin, Pencil, Phone } from 'lucide-react'
import { useCallback, useEffect, useState, type ReactNode } from 'react'
import { certificateApi } from '@/api/certificate'
import { educationApi } from '@/api/education'
import { languageApi } from '@/api/language'
import { profileApi } from '@/api/profile'
import { projectApi } from '@/api/project'
import { skillApi } from '@/api/skill'
import type { Certificate, Education, Language, Profile, Project, Skill, WorkExperience } from '@/api/types'
import { workExperienceApi } from '@/api/workExperience'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { LoadingState } from '@/components/ui/spinner'
import { ApiError } from '@/lib/apiClient'
import { formatIsoDate } from '@/lib/istanbul'
import EditProfileDialog from './EditProfileDialog'
import ExportCvDialog from './ExportCvDialog'
import ProfileAvatar from './ProfileAvatar'
import ProfilePhotoDialog from './ProfilePhotoDialog'

interface OverviewData {
  profile: Profile
  work: WorkExperience[]
  education: Education[]
  skills: Skill[]
  projects: Project[]
  certificates: Certificate[]
  languages: Language[]
}

const MONTH = { month: 'short', year: 'numeric' } as const

function dateRange(start: string | null, end: string | null, current = false): string {
  const from = start ? formatIsoDate(start, MONTH) : null
  const to = current ? 'Present' : end ? formatIsoDate(end, MONTH) : null
  if (!from && !to) return ''
  return [from, to].filter(Boolean).join(' – ')
}

function Section({ title, empty, isEmpty, children }: { title: string; empty: string; isEmpty: boolean; children: ReactNode }) {
  return (
    <section className="rounded-lg border border-border bg-card p-5">
      <h2 className="mb-3 text-xs font-semibold uppercase tracking-wide text-muted-foreground">{title}</h2>
      {isEmpty ? <p className="text-sm text-muted-foreground">{empty}</p> : children}
    </section>
  )
}

function groupSkills(skills: Skill[]): [string, string[]][] {
  const groups = new Map<string, string[]>()
  for (const skill of skills) {
    const key = skill.category?.trim() || 'Other'
    groups.set(key, [...(groups.get(key) ?? []), skill.name])
  }
  return [...groups.entries()]
}

export default function OverviewTab() {
  const [data, setData] = useState<OverviewData | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [editOpen, setEditOpen] = useState(false)
  const [photoOpen, setPhotoOpen] = useState(false)
  const [exportOpen, setExportOpen] = useState(false)

  const load = useCallback(() => {
    setError(null)
    Promise.all([
      profileApi.get(),
      workExperienceApi.list(),
      educationApi.list(),
      skillApi.list(),
      projectApi.list(),
      certificateApi.list(),
      languageApi.list(),
    ])
      .then(([profile, work, education, skills, projects, certificates, languages]) =>
        setData({ profile, work, education, skills, projects, certificates, languages }),
      )
      .catch((err) => setError(err instanceof ApiError ? err.message : 'Could not load your profile.'))
  }, [])

  useEffect(load, [load])

  if (error) {
    return (
      <div role="alert" className="space-y-3 rounded-lg border border-destructive/30 bg-destructive/5 p-4 text-sm text-destructive">
        <p>{error}</p>
        <Button variant="outline" size="sm" onClick={load}>
          Retry
        </Button>
      </div>
    )
  }
  if (!data) return <LoadingState label="Loading profile…" />

  const { profile, work, education, skills, projects, certificates, languages } = data
  const setProfile = (next: Profile) => setData({ ...data, profile: next })
  const summary = profile.professionalSummary ?? profile.generatedSummary
  const links = [
    ['LinkedIn', profile.linkedinUrl],
    ['GitHub', profile.githubUrl],
    ['Website', profile.websiteUrl],
  ].filter((entry): entry is [string, string] => Boolean(entry[1]))

  return (
    <div className="space-y-4">
      <header className="flex flex-col gap-5 rounded-lg border border-border bg-card p-6 sm:flex-row sm:items-start">
        <div className="flex flex-col items-center gap-2">
          <ProfileAvatar name={profile.fullName} hasPhoto={profile.hasPhoto} version={profile.updatedAt} />
          <button
            type="button"
            onClick={() => setPhotoOpen(true)}
            className="inline-flex items-center gap-1 text-xs font-medium text-primary hover:underline"
          >
            <Camera className="h-3 w-3" />
            {profile.hasPhoto ? 'Change photo' : 'Upload photo'}
          </button>
        </div>
        <div className="min-w-0 flex-1 space-y-1">
          <h2 className="text-2xl font-semibold text-foreground">{profile.fullName || 'Your name'}</h2>
          <p className="text-sm text-muted-foreground">{profile.targetPosition || 'Add your professional title'}</p>
          <div className="flex flex-wrap gap-x-4 gap-y-1 pt-2 text-sm text-muted-foreground">
            {profile.email && (
              <span className="inline-flex items-center gap-1">
                <Mail className="h-3.5 w-3.5" />
                {profile.email}
              </span>
            )}
            {profile.phone && (
              <span className="inline-flex items-center gap-1">
                <Phone className="h-3.5 w-3.5" />
                {profile.phone}
              </span>
            )}
            {profile.location && (
              <span className="inline-flex items-center gap-1">
                <MapPin className="h-3.5 w-3.5" />
                {profile.location}
              </span>
            )}
            {!profile.email && !profile.phone && !profile.location && <span>No contact information yet.</span>}
          </div>
        </div>
        <div className="flex shrink-0 flex-wrap gap-2 sm:flex-col">
          <Button size="sm" onClick={() => setEditOpen(true)}>
            <Pencil className="h-4 w-4" />
            Edit Profile
          </Button>
          <Button size="sm" variant="outline" onClick={() => setExportOpen(true)}>
            <Download className="h-4 w-4" />
            Export CV (.docx)
          </Button>
        </div>
      </header>

      <Section title="Professional summary" empty="Add work experience, skills or projects, or write your own summary with Edit Profile." isEmpty={!summary}>
        <p className="whitespace-pre-line text-sm text-foreground">{summary}</p>
        {profile.professionalSummary ? (
          <Badge variant="outline" className="mt-3">
            Written by you
          </Badge>
        ) : (
          <p className="mt-3 text-xs text-muted-foreground">Generated from your saved profile data. Use Edit Profile to write your own.</p>
        )}
      </Section>

      <Section title="Work experience" empty="No work experience added yet." isEmpty={work.length === 0}>
        <ul className="space-y-4">
          {work.map((w) => (
            <li key={w.id}>
              <p className="text-sm font-medium text-foreground">
                {w.title} <span className="font-normal text-muted-foreground">· {w.company}</span>
              </p>
              <p className="text-xs text-muted-foreground">{dateRange(w.startDate, w.endDate, w.current)}</p>
              {w.description && <p className="mt-1 whitespace-pre-line text-sm text-foreground">{w.description}</p>}
            </li>
          ))}
        </ul>
      </Section>

      <Section title="Education" empty="No education added yet." isEmpty={education.length === 0}>
        <ul className="space-y-3">
          {education.map((e) => (
            <li key={e.id}>
              <p className="text-sm font-medium text-foreground">{e.institution}</p>
              <p className="text-sm text-muted-foreground">{[e.degree, e.fieldOfStudy].filter(Boolean).join(', ')}</p>
              <p className="text-xs text-muted-foreground">{dateRange(e.startDate, e.endDate)}</p>
            </li>
          ))}
        </ul>
      </Section>

      <Section title="Technical skills" empty="No skills added yet. Add them in Career Development." isEmpty={skills.length === 0}>
        <div className="space-y-2">
          {groupSkills(skills).map(([category, names]) => (
            <div key={category} className="flex flex-wrap items-baseline gap-2 text-sm">
              <span className="w-36 shrink-0 text-muted-foreground">{category}</span>
              <div className="flex flex-wrap gap-1.5">
                {names.map((name) => (
                  <Badge key={name} variant="outline">
                    {name}
                  </Badge>
                ))}
              </div>
            </div>
          ))}
        </div>
      </Section>

      <Section title="Portfolio projects" empty="No projects added yet." isEmpty={projects.length === 0}>
        <ul className="space-y-3">
          {projects.map((p) => (
            <li key={p.id}>
              <p className="text-sm font-medium text-foreground">{p.name}</p>
              {p.description && <p className="text-sm text-muted-foreground">{p.description}</p>}
              {p.techStack && <p className="text-xs text-muted-foreground">{p.techStack}</p>}
            </li>
          ))}
        </ul>
      </Section>

      <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
        <Section title="Certifications" empty="No certifications added yet." isEmpty={certificates.length === 0}>
          <ul className="space-y-2 text-sm">
            {certificates.map((c) => (
              <li key={c.id}>
                <span className="font-medium text-foreground">{c.name}</span>
                {c.issuingOrganization && <span className="text-muted-foreground"> · {c.issuingOrganization}</span>}
              </li>
            ))}
          </ul>
        </Section>
        <Section title="Languages" empty="No languages added yet." isEmpty={languages.length === 0}>
          <ul className="space-y-2 text-sm">
            {languages.map((l) => (
              <li key={l.id}>
                <span className="font-medium text-foreground">{l.name}</span>
                <span className="text-muted-foreground"> · {l.proficiency.toLowerCase().replace('_', ' ')}</span>
              </li>
            ))}
          </ul>
        </Section>
      </div>

      <Section title="Professional links" empty="No links added yet." isEmpty={links.length === 0}>
        <ul className="space-y-1 text-sm">
          {links.map(([label, url]) => (
            <li key={label}>
              <a href={url} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 text-primary hover:underline">
                {label}
                <ExternalLink className="h-3 w-3" />
              </a>
            </li>
          ))}
        </ul>
      </Section>

      <EditProfileDialog profile={profile} open={editOpen} onOpenChange={setEditOpen} onSaved={setProfile} />
      <ProfilePhotoDialog profile={profile} open={photoOpen} onOpenChange={setPhotoOpen} onChanged={setProfile} />
      <ExportCvDialog profile={profile} projects={projects} open={exportOpen} onOpenChange={setExportOpen} />
    </div>
  )
}
