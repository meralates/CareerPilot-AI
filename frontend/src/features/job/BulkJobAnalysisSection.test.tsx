import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { bulkJobAnalysisApi } from '@/api/bulkJobAnalysis'
import type { BulkJobAnalysisResult, JobPostingAnalysisStatus } from '@/api/types'
import { BulkJobAnalysisSection } from './BulkJobAnalysisSection'

vi.mock('@/api/bulkJobAnalysis', () => ({
  bulkJobAnalysisApi: { candidates: vi.fn(), analyze: vi.fn() },
}))

const candidates: JobPostingAnalysisStatus[] = [
  { jobPostingId: 1, company: 'Acme', position: 'Backend Engineer', seniority: 'Senior', hasAnalysis: true, outdated: false },
  { jobPostingId: 2, company: 'Nimbus', position: 'Platform Engineer', seniority: null, hasAnalysis: false, outdated: false },
]

const result: BulkJobAnalysisResult = {
  selectedCount: 2,
  analyzedCount: 1,
  notAnalyzedCount: 1,
  outdatedCount: 0,
  coverageRate: 50,
  notAnalyzedJobPostings: [candidates[1]],
  outdatedJobPostings: [],
  importanceDistribution: { mandatory: 2, preferred: 1, unspecified: 0 },
  matchDistribution: { met: 1, partial: 0, missing: 2, unverified: 0 },
  technologyFrequency: [
    { name: 'Kubernetes', occurrenceCount: 1, mandatoryCount: 1, preferredCount: 0, unspecifiedCount: 0, metCount: 0, partialCount: 0, missingCount: 1, unverifiedCount: 0 },
  ],
  topSkillGaps: [
    { name: 'Kubernetes', occurrenceCount: 1, mandatoryCount: 1, preferredCount: 0, unspecifiedCount: 0, metCount: 0, partialCount: 0, missingCount: 1, unverifiedCount: 0 },
  ],
  disclaimer: 'This summary only reflects the job postings you selected.',
}

describe('BulkJobAnalysisSection', () => {
  it('lists candidates with Not analyzed badges and runs the analysis for selected ones', async () => {
    vi.mocked(bulkJobAnalysisApi.candidates).mockResolvedValue(candidates)
    vi.mocked(bulkJobAnalysisApi.analyze).mockResolvedValue(result)

    render(<BulkJobAnalysisSection />)

    expect(await screen.findByText(/Backend Engineer/)).toBeInTheDocument()
    expect(screen.getByText('Not analyzed')).toBeInTheDocument()

    fireEvent.click(screen.getAllByRole('checkbox')[0])
    fireEvent.click(screen.getAllByRole('checkbox')[1])
    fireEvent.click(screen.getByText('Analyze 2 selected'))

    await waitFor(() => expect(bulkJobAnalysisApi.analyze).toHaveBeenCalledWith([1, 2]))
    expect(await screen.findByText('Your top skill gaps')).toBeInTheDocument()
    expect(screen.getByText(result.disclaimer)).toBeInTheDocument()
  })

  it('shows an empty state when no job postings match the filters', async () => {
    vi.mocked(bulkJobAnalysisApi.candidates).mockResolvedValue([])

    render(<BulkJobAnalysisSection />)

    expect(await screen.findByText('No job postings match these filters')).toBeInTheDocument()
  })
})
