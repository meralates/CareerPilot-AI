import { ChevronDown, KeyRound, LogOut, SquareUserRound } from 'lucide-react'
import { useEffect, useState, type FormEvent, type ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { settingsApi, type AiSettings } from '@/api/settings'
import { Button, buttonVariants } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle, DialogTrigger } from '@/components/ui/dialog'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { useAuth, type AuthUser } from '@/features/auth/AuthContext'
import { ApiError, setStoredToken } from '@/lib/apiClient'

/** Matches the backend version in backend/pom.xml. */
const APP_VERSION = '0.0.1'

function Section({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="space-y-3 rounded-lg border border-border bg-card p-4">
      <h2 className="text-sm font-semibold text-foreground">{title}</h2>
      {children}
    </section>
  )
}

function ChangePassword() {
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [confirm, setConfirm] = useState('')
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState<{ error: boolean; text: string } | null>(null)

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (next.length < 8 || !/[A-Za-z]/.test(next) || !/\d/.test(next)) {
      return setMessage({ error: true, text: 'The new password needs at least 8 characters, with a letter and a number.' })
    }
    if (next !== confirm) return setMessage({ error: true, text: 'The new passwords do not match.' })
    setBusy(true)
    setMessage(null)
    try {
      const { token } = await settingsApi.changePassword(current, next)
      setStoredToken(token)
      setCurrent('')
      setNext('')
      setConfirm('')
      setMessage({ error: false, text: 'Password changed. Other sessions have been signed out.' })
    } catch (err) {
      setMessage({ error: true, text: err instanceof ApiError ? err.message : 'Could not change the password.' })
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} className="space-y-3">
      <div>
        <Label htmlFor="currentPassword">Current password</Label>
        <Input id="currentPassword" type="password" autoComplete="current-password" required value={current} onChange={(e) => setCurrent(e.target.value)} />
      </div>
      <div>
        <Label htmlFor="newPassword">New password</Label>
        <Input id="newPassword" type="password" autoComplete="new-password" required value={next} onChange={(e) => setNext(e.target.value)} />
      </div>
      <div>
        <Label htmlFor="confirmPassword">Confirm new password</Label>
        <Input id="confirmPassword" type="password" autoComplete="new-password" required value={confirm} onChange={(e) => setConfirm(e.target.value)} />
      </div>
      {message && (
        <p role={message.error ? 'alert' : 'status'} className={`text-sm ${message.error ? 'text-destructive' : 'text-foreground'}`}>
          {message.text}
        </p>
      )}
      <Button type="submit" size="sm" disabled={busy}>
        {busy ? 'Changing…' : 'Change password'}
      </Button>
    </form>
  )
}

function Disclosure({ title, children }: { title: string; children: ReactNode }) {
  return (
    <details className="group py-2">
      <summary className="flex cursor-pointer list-none items-center justify-between gap-2 text-sm font-medium text-foreground [&::-webkit-details-marker]:hidden">
        {title}
        <ChevronDown aria-hidden="true" className="h-4 w-4 shrink-0 text-muted-foreground transition-transform group-open:rotate-180" />
      </summary>
      <p className="pt-1 text-sm text-muted-foreground">{children}</p>
    </details>
  )
}

function Segmented<T extends string>({
  label,
  value,
  options,
  onChange,
}: {
  label: string
  value: T
  options: [T, string][]
  onChange: (value: T) => void
}) {
  return (
    <fieldset className="flex flex-wrap items-center justify-between gap-2 py-2">
      <legend className="sr-only">{label}</legend>
      <span aria-hidden="true" className="text-sm text-foreground">{label}</span>
      <div className="inline-flex rounded-md bg-secondary p-0.5">
        {options.map(([option, text]) => (
          <label
            key={option}
            className="cursor-pointer rounded px-3 py-1 text-sm text-muted-foreground has-checked:bg-card has-checked:font-medium has-checked:text-foreground has-checked:shadow-sm has-focus-visible:ring-2 has-focus-visible:ring-ring"
          >
            <input type="radio" name={label} className="sr-only" checked={value === option} onChange={() => onChange(option)} />
            {text}
          </label>
        ))}
      </div>
    </fieldset>
  )
}

function AiPreferences() {
  const [settings, setSettings] = useState<AiSettings | null>(null)
  const [message, setMessage] = useState('')

  useEffect(() => {
    settingsApi.getAi().then(setSettings).catch(() => setMessage('Could not load your AI preferences.'))
  }, [])

  async function save(next: AiSettings) {
    const previous = settings
    setSettings(next)
    setMessage('')
    try {
      await settingsApi.saveAi(next)
      setMessage('Saved.')
    } catch {
      setSettings(previous)
      setMessage('Could not save your AI preferences.')
    }
  }

  return (
    <Section title="AI Preferences">
      {settings && (
        <div className="divide-y divide-border">
          <Segmented
            label="Analysis language"
            value={settings.analysisLanguage}
            options={[['ENGLISH', 'English'], ['TURKISH', 'Turkish']]}
            onChange={(analysisLanguage) => save({ ...settings, analysisLanguage })}
          />
          <Segmented
            label="Analysis detail"
            value={settings.analysisDetail}
            options={[['CONCISE', 'Concise'], ['DETAILED', 'Detailed']]}
            onChange={(analysisDetail) => save({ ...settings, analysisDetail })}
          />
        </div>
      )}
      <p className="text-xs text-muted-foreground">
        Language applies to new AI explanations (job analysis, CV optimizer, interview preparation, career reports, roadmap);
        saved results keep their language. Suggested CV wording stays in your CV's language, and the interface and automatic
        notes stay in English. Detailed opens the detail sections of a job analysis by default.
      </p>
      {message && <p role="status" className="text-sm text-muted-foreground">{message}</p>}
    </Section>
  )
}

export default function SettingsPage() {
  const { logout } = useAuth()
  const [account, setAccount] = useState<AuthUser | null>(null)

  useEffect(() => {
    settingsApi.account().then(setAccount).catch(() => setAccount(null))
  }, [])

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-2xl font-semibold text-foreground">Settings</h1>
        <p className="text-sm text-muted-foreground">Your account, AI preferences and data.</p>
      </div>

      {/* Two independent columns so a tall card never leaves a gap beside it; one column on small screens. */}
      <div className="grid items-start gap-4 lg:grid-cols-2">
        <div className="space-y-4">
          <Section title="Account & Security">
            <div>
              <p className="text-sm text-foreground">{account ? `${account.firstName} ${account.lastName}`.trim() : '—'}</p>
              <p className="break-all text-sm text-muted-foreground">{account?.email}</p>
            </div>
            <div className="flex flex-wrap gap-2">
              <Link to="/profile" className={buttonVariants({ variant: 'outline', size: 'sm' })}>
                <SquareUserRound className="h-4 w-4" />
                Edit profile
              </Link>
              <Dialog>
                <DialogTrigger asChild>
                  <Button variant="outline" size="sm">
                    <KeyRound className="h-4 w-4" />
                    Change password
                  </Button>
                </DialogTrigger>
                <DialogContent className="w-[calc(100%-2rem)] max-w-sm">
                  <DialogHeader>
                    <DialogTitle>Change password</DialogTitle>
                    <DialogDescription>At least 8 characters, with a letter and a number.</DialogDescription>
                  </DialogHeader>
                  <ChangePassword />
                </DialogContent>
              </Dialog>
            </div>
          </Section>

          <AiPreferences />

          <Section title="Session">
            <Button variant="outline" size="sm" onClick={logout}>
              <LogOut className="h-4 w-4" />
              Sign out
            </Button>
          </Section>
        </div>

        <div className="space-y-4">
          <Section title="Privacy & Data">
            <div className="divide-y divide-border">
              <Disclosure title="Used in AI analysis">
                Target position, CV text, professional summary, skills with levels and notes, work experience, education, certifications, languages and portfolio projects. Roadmaps also use the skills and objectives you enter; career reports also use application counts and rejection reason categories.
              </Disclosure>
              <Disclosure title="Sent to an external provider">
                When you start an AI action, that data and the job posting text are sent through OpenRouter to the configured AI model. Email addresses and phone numbers are automatically masked in CV text, job posting text, the profile summary and project descriptions. This masking is pattern-based and can miss details; other fields are sent as you wrote them. How the provider handles data is governed by its own terms.
              </Disclosure>
              <Disclosure title="Storage">
                Analyses and reports are saved in this application's database under your account and are not deleted automatically. Deleting a job posting deletes its analyses; reports can be deleted on the Career Reports page.
              </Disclosure>
              <Disclosure title="Network Hub">
                Your contacts and their contact details are not sent to the AI provider. Company matching happens inside the application.
              </Disclosure>
            </div>
          </Section>

          <Section title="About CareerPilot AI">
            <p className="text-sm text-foreground">CareerPilot AI · version {APP_VERSION}</p>
            <p className="text-sm text-muted-foreground">An AI-assisted personal career management platform: job analysis, applications, networking and development planning.</p>
            <p className="text-sm text-muted-foreground">Java 21 · Spring Boot · PostgreSQL · React · TypeScript · Vite · Tailwind CSS · OpenRouter · Docker</p>
          </Section>
        </div>
      </div>
    </div>
  )
}
