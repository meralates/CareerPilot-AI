import { ArrowLeft, Pencil, Plus, Users } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { applicationApi } from '@/api/application'
import { jobApi } from '@/api/job'
import type { Application, ApplicationInput, ApplicationStatus, Contact, JobPosting, JobPostingInput } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { EmptyState } from '@/components/ui/empty-state'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { LoadingState } from '@/components/ui/spinner'
import { useToast } from '@/components/ui/toast'
import type { StatusChangeOptions } from '@/api/application'
import { RejectionFeedbackEditor } from '@/features/job/RejectionFeedbackEditor'
import { ApplicationFormDialog } from '@/features/job/ApplicationFormDialog'
import { ScheduleInterviewDialog } from '@/features/job/ScheduleInterviewDialog'
import { StatusChangeDialog } from '@/features/job/StatusChangeDialog'
import { CvOptimizerSection } from '@/features/job/CvOptimizerSection'
import { InterviewPreparationSection } from '@/features/job/InterviewPreparationSection'
import { JobAnalysisSection } from '@/features/job/JobAnalysisSection'
import { JobFormDialog } from '@/features/job/JobFormDialog'
import { ApplicationStatusBadge } from '@/features/job/statusBadge'
import { ApiError } from '@/lib/apiClient'
import { formatInstantIstanbul } from '@/lib/istanbul'

const STATUSES: ApplicationStatus[] = ['SAVED', 'APPLIED', 'ASSESSMENT', 'INTERVIEW', 'OFFER', 'REJECTED', 'WITHDRAWN']

export default function JobDetailPage() {
  const { jobId } = useParams<{ jobId: string }>()
  const navigate = useNavigate()
  const { showSuccess } = useToast()
  const [job, setJob] = useState<JobPosting | null>(null)
  const [applications, setApplications] = useState<Application[]>([])
  const [contacts, setContacts] = useState<Contact[]>([])
  const [pendingStatus, setPendingStatus] = useState<{ application: Application; status: ApplicationStatus } | null>(null)
  const [scheduling, setScheduling] = useState<{ application: Application; eventId: number; scheduledAt: string | null } | null>(null)
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [editDialogOpen, setEditDialogOpen] = useState(false)
  const [applicationDialogOpen, setApplicationDialogOpen] = useState(false)
  const [editingApplication, setEditingApplication] = useState<Application | null>(null)

  function reload() {
    if (!jobId) return
    const id = Number(jobId)
    setIsLoading(true)
    setError(null)
    Promise.all([jobApi.get(id), applicationApi.listForJob(id), jobApi.sameCompanyContacts(id)])
      .then(([jobData, applicationsData, contactsData]) => {
        setJob(jobData)
        setApplications(applicationsData)
        setContacts(contactsData)
      })
      .catch((err) => setError(err instanceof ApiError ? err.message : 'Failed to load this job posting.'))
      .finally(() => setIsLoading(false))
  }

  useEffect(reload, [jobId])

  async function handleUpdateJob(input: JobPostingInput) {
    if (!job) return
    const updated = await jobApi.update(job.id, input)
    setJob(updated)
    showSuccess('Job posting updated.')
  }

  async function handleCreateApplication(input: ApplicationInput) {
    await applicationApi.create(input)
    showSuccess('Application added.')
    reload()
  }

  async function handleUpdateApplication(input: ApplicationInput) {
    if (!editingApplication) return
    await applicationApi.update(editingApplication.id, input)
    showSuccess('Application updated.')
    reload()
  }

  function openEditApplication(application: Application) {
    setEditingApplication(application)
    setApplicationDialogOpen(true)
  }

  function openAddApplication() {
    setEditingApplication(null)
    setApplicationDialogOpen(true)
  }

  async function handleStatusChange(options: StatusChangeOptions) {
    if (!pendingStatus) return
    const { application, status } = pendingStatus
    const updated = await applicationApi.changeStatus(application.id, status, options)
    setApplications((current) => current.map((a) => (a.id === updated.id ? updated : a)))
    showSuccess(`Status changed to ${status}.`)
  }

  async function handleSchedule(scheduledAt: string | null) {
    if (!scheduling) return
    const updated = await applicationApi.scheduleInterview(scheduling.application.id, scheduling.eventId, scheduledAt)
    setApplications((current) => current.map((a) => (a.id === updated.id ? updated : a)))
    showSuccess(scheduledAt ? 'Interview date saved.' : 'Interview date cleared.')
  }

  if (isLoading) return <LoadingState label="Loading job posting…" />
  if (error || !job) return <p className="text-sm text-destructive">{error ?? 'Job posting not found.'}</p>

  return (
    <div className="space-y-6">
      <button
        onClick={() => navigate('/jobs')}
        className="flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground"
      >
        <ArrowLeft className="h-4 w-4" />
        Back to job postings
      </button>

      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-foreground">{job.position}</h1>
          <p className="text-muted-foreground">
            {job.company}
            {job.location ? ` · ${job.location}` : ''}
            {job.workMode ? ` · ${job.workMode.replace('_', '-')}` : ''}
          </p>
          {job.deadline && <p className="text-sm text-muted-foreground">Deadline: {job.deadline}</p>}
        </div>
        <Button variant="outline" onClick={() => setEditDialogOpen(true)}>
          <Pencil className="h-4 w-4" />
          Edit
        </Button>
      </div>

      <div className="rounded-lg border border-border bg-card p-4">
        <p className="mb-2 text-sm font-medium text-foreground">Full description</p>
        <p className="whitespace-pre-wrap text-sm text-muted-foreground">{job.fullText}</p>
      </div>

      <JobAnalysisSection jobId={job.id} />

      <CvOptimizerSection jobId={job.id} />

      <InterviewPreparationSection jobId={job.id} />

      {contacts.length > 0 && (
        <div className="rounded-lg border border-secondary bg-accent p-4">
          <div className="mb-2 flex items-center gap-2 text-sm font-medium text-accent-foreground">
            <Users className="h-4 w-4" />
            Contacts at {job.company}
          </div>
          <ul className="space-y-1 text-sm">
            {contacts.map((contact) => (
              <li key={contact.id}>
                <button onClick={() => navigate(`/network/${contact.id}`)} className="text-primary hover:underline">
                  {contact.fullName}
                </button>
                {contact.title && <span className="text-muted-foreground"> — {contact.title}</span>}
              </li>
            ))}
          </ul>
        </div>
      )}

      <div className="flex items-center justify-between">
        <h2 className="text-lg font-semibold text-foreground">Applications</h2>
        <Button size="sm" onClick={openAddApplication}>
          <Plus className="h-4 w-4" />
          Add application
        </Button>
      </div>

      {applications.length === 0 ? (
        <EmptyState
          icon={Plus}
          title="No applications yet"
          description="Save this job, then record an application when you apply."
        />
      ) : (
        <div className="space-y-4">
          {applications.map((application) => (
            <div key={application.id} className="rounded-lg border border-border bg-card p-4">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex items-center gap-2">
                  <ApplicationStatusBadge status={application.status} />
                  <span className="text-sm text-muted-foreground">
                    {application.appliedDate ? `Applied ${application.appliedDate}` : 'Not yet applied'}
                  </span>
                </div>
                <div className="flex items-center gap-2">
                  <Select value={application.status} onValueChange={(value) => setPendingStatus({ application, status: value as ApplicationStatus })}>
                    <SelectTrigger className="w-44">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      {STATUSES.map((status) => (
                        <SelectItem key={status} value={status}>
                          {status}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                  <Button variant="outline" size="sm" onClick={() => openEditApplication(application)}>
                    <Pencil className="h-4 w-4" />
                    Edit
                  </Button>
                </div>
              </div>

              {application.notes && <p className="mt-2 text-sm text-foreground">{application.notes}</p>}
              {application.status === 'REJECTED' && (
                <RejectionFeedbackEditor
                  application={application}
                  onChanged={(updated) => setApplications((current) => current.map((a) => (a.id === updated.id ? updated : a)))}
                />
              )}

              {application.firstResponseAt && (
                <p className="mt-2 text-xs text-muted-foreground">
                  First response: {new Date(application.firstResponseAt).toLocaleDateString()}
                </p>
              )}
              {application.interviewDates.length > 0 && (
                <p className="text-xs text-muted-foreground">
                  Interviews: {application.interviewDates.map((d) => formatInstantIstanbul(d)).join(', ')}
                </p>
              )}

              <div className="mt-3">
                <p className="mb-1 text-xs font-medium uppercase text-muted-foreground">Status history</p>
                <ol className="space-y-1 border-l border-border pl-3 text-xs text-muted-foreground">
                  {application.statusHistory.map((event) => (
                    <li key={event.id}>
                      <Badge variant="outline" className="mr-2">
                        {event.status}
                      </Badge>
                      {formatInstantIstanbul(event.eventAt)}
                      {event.notes ? ` — ${event.notes}` : ''}
                      {event.responseSource === 'COMPANY_RESPONSE' && (
                        <Badge variant="success" className="ml-2">
                          Company response
                        </Badge>
                      )}
                      {event.responseSource === 'AUTO_ACKNOWLEDGEMENT' && (
                        <Badge variant="outline" className="ml-2">
                          Auto-acknowledgement
                        </Badge>
                      )}
                      {event.status === 'INTERVIEW' && (
                        <>
                          {' · '}
                          {event.scheduledAt ? `Scheduled ${formatInstantIstanbul(event.scheduledAt)}` : 'No date set'}
                          <button
                            type="button"
                            className="ml-2 text-primary underline"
                            onClick={() => setScheduling({ application, eventId: event.id, scheduledAt: event.scheduledAt })}
                          >
                            {event.scheduledAt ? 'Change' : 'Set date'}
                          </button>
                        </>
                      )}
                    </li>
                  ))}
                </ol>
              </div>
            </div>
          ))}
        </div>
      )}

      <StatusChangeDialog
        open={pendingStatus !== null}
        onOpenChange={(open) => !open && setPendingStatus(null)}
        status={pendingStatus?.status ?? null}
        onSubmit={handleStatusChange}
      />
      <ScheduleInterviewDialog
        open={scheduling !== null}
        onOpenChange={(open) => !open && setScheduling(null)}
        scheduledAt={scheduling?.scheduledAt ?? null}
        onSubmit={handleSchedule}
      />
      <JobFormDialog open={editDialogOpen} onOpenChange={setEditDialogOpen} job={job} onSubmit={handleUpdateJob} />
      <ApplicationFormDialog
        open={applicationDialogOpen}
        onOpenChange={(open) => {
          setApplicationDialogOpen(open)
          if (!open) setEditingApplication(null)
        }}
        jobPostingId={job.id}
        application={editingApplication}
        onSubmit={editingApplication ? handleUpdateApplication : handleCreateApplication}
      />
    </div>
  )
}
