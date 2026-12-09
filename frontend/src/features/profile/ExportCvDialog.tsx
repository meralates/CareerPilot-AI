import { Download } from 'lucide-react'
import { useEffect, useState } from 'react'
import { profileApi } from '@/api/profile'
import type { CvSection, Profile, Project } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { useToast } from '@/components/ui/toast'
import { ApiError } from '@/lib/apiClient'

const SECTIONS: { value: CvSection; label: string }[] = [
  { value: 'SUMMARY', label: 'Professional summary' },
  { value: 'EXPERIENCE', label: 'Work experience' },
  { value: 'EDUCATION', label: 'Education' },
  { value: 'SKILLS', label: 'Technical skills' },
  { value: 'PROJECTS', label: 'Selected projects' },
  { value: 'CERTIFICATIONS', label: 'Certifications' },
  { value: 'LANGUAGES', label: 'Languages' },
  { value: 'LINKS', label: 'Professional links' },
]

function Check({ id, label, checked, onChange }: { id: string; label: string; checked: boolean; onChange: (v: boolean) => void }) {
  return (
    <label htmlFor={id} className="flex items-center gap-2 text-sm text-foreground">
      <input id={id} type="checkbox" className="h-4 w-4 accent-primary" checked={checked} onChange={(e) => onChange(e.target.checked)} />
      {label}
    </label>
  )
}

export default function ExportCvDialog({
  profile,
  projects,
  open,
  onOpenChange,
}: {
  profile: Profile
  projects: Project[]
  open: boolean
  onOpenChange: (open: boolean) => void
}) {
  const { showSuccess } = useToast()
  const [sections, setSections] = useState<Set<CvSection>>(new Set(SECTIONS.map((s) => s.value)))
  const [projectIds, setProjectIds] = useState<Set<number>>(new Set())
  const [includePhoto, setIncludePhoto] = useState(false)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (open) {
      setProjectIds(new Set(projects.map((p) => p.id)))
      setError('')
    }
  }, [open, projects])

  function toggle<T>(set: Set<T>, value: T, on: boolean): Set<T> {
    const next = new Set(set)
    if (on) next.add(value)
    else next.delete(value)
    return next
  }

  async function download() {
    setBusy(true)
    setError('')
    try {
      const blob = await profileApi.exportCv({
        sections: [...sections],
        projectIds: [...projectIds],
        includePhoto: includePhoto && profile.hasPhoto,
      })
      const url = URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = 'CareerPilot-CV.docx'
      link.click()
      URL.revokeObjectURL(url)
      showSuccess('CV exported.')
      onOpenChange(false)
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not export the CV.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="max-h-[90vh] max-w-lg overflow-y-auto">
        <DialogHeader>
          <DialogTitle>Export CV (.docx)</DialogTitle>
          <DialogDescription>
            Builds an editable Word CV from your saved profile. Your Master and Application CV files are not changed.
          </DialogDescription>
        </DialogHeader>
        <div className="space-y-4">
          <div className="space-y-2">
            <p className="text-sm font-medium text-foreground">Sections</p>
            {SECTIONS.map((s) => (
              <Check key={s.value} id={`sec-${s.value}`} label={s.label} checked={sections.has(s.value)} onChange={(v) => setSections(toggle(sections, s.value, v))} />
            ))}
          </div>
          {sections.has('PROJECTS') && (
            <div className="space-y-2">
              <p className="text-sm font-medium text-foreground">Projects to include</p>
              {projects.length === 0 ? (
                <p className="text-sm text-muted-foreground">You have no portfolio projects yet.</p>
              ) : (
                projects.map((p) => (
                  <Check key={p.id} id={`proj-${p.id}`} label={p.name} checked={projectIds.has(p.id)} onChange={(v) => setProjectIds(toggle(projectIds, p.id, v))} />
                ))
              )}
            </div>
          )}
          <div>
            <Check id="include-photo" label="Include profile photo" checked={includePhoto && profile.hasPhoto} onChange={setIncludePhoto} />
            {!profile.hasPhoto && <p className="ml-6 text-xs text-muted-foreground">Upload a profile photo to enable this option.</p>}
            {profile.hasPhoto && <p className="ml-6 text-xs text-muted-foreground">Photos can reduce compatibility with applicant tracking systems.</p>}
          </div>
          {error && (
            <p role="alert" className="text-sm text-destructive">
              {error}
            </p>
          )}
        </div>
        <DialogFooter>
          <Button type="button" variant="outline" onClick={() => onOpenChange(false)}>
            Cancel
          </Button>
          <Button type="button" disabled={busy || sections.size === 0} onClick={download}>
            <Download className="h-4 w-4" />
            {busy ? 'Exporting…' : 'Download .docx'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  )
}
