import { Briefcase } from 'lucide-react'
import { useEffect, useState } from 'react'
import { jobApi } from '@/api/job'
import type { JobPosting } from '@/api/types'
import { EmptyState } from '@/components/ui/empty-state'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { CvOptimizerSection } from '@/features/job/CvOptimizerSection'
import { InterviewPreparationSection } from '@/features/job/InterviewPreparationSection'
import SkillsTab from '@/features/profile/SkillsTab'
import { RoadmapSection } from '@/features/roadmap/RoadmapSection'

export default function CareerDevelopmentPage() {
  const [jobs, setJobs] = useState<JobPosting[]>([])
  const [jobsLoaded, setJobsLoaded] = useState(false)
  const [selectedJobId, setSelectedJobId] = useState<number | null>(null)

  useEffect(() => {
    jobApi
      .search({ size: 100 })
      .then((page) => setJobs(page.items ?? []))
      .finally(() => setJobsLoaded(true))
  }, [])

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-foreground">Career Development</h1>
        <p className="text-sm text-muted-foreground">
          Track your skill levels and learning goals, then pick a job posting below to generate AI interview
          preparation and CV recommendations.
        </p>
      </div>
      <SkillsTab />

      <div className="border-t border-border pt-6">
        <RoadmapSection />
      </div>

      <div className="space-y-4 border-t border-border pt-6">
        <h2 className="text-lg font-semibold text-foreground">AI Interview &amp; CV Assistant</h2>

        {jobsLoaded && jobs.length === 0 && (
          <EmptyState
            icon={Briefcase}
            title="No job postings yet"
            description="Add a job posting first, then come back here to prepare for it."
          />
        )}

        {jobs.length > 0 && (
          <Select
            value={selectedJobId !== null ? String(selectedJobId) : undefined}
            onValueChange={(value) => setSelectedJobId(Number(value))}
          >
            <SelectTrigger className="w-80">
              <SelectValue placeholder="Select a job posting" />
            </SelectTrigger>
            <SelectContent>
              {jobs.map((job) => (
                <SelectItem key={job.id} value={String(job.id)}>
                  {job.position} · {job.company}
                </SelectItem>
              ))}
            </SelectContent>
          </Select>
        )}

        {selectedJobId !== null && (
          <div className="space-y-6">
            <InterviewPreparationSection jobId={selectedJobId} />
            <CvOptimizerSection jobId={selectedJobId} />
          </div>
        )}
      </div>
    </div>
  )
}
