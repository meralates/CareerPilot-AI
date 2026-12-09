import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { jobAnalysisApi } from '@/api/jobAnalysis'
import type { JobAnalysis } from '@/api/types'
import { ApiError } from '@/lib/apiClient'
import { JobAnalysisSection } from './JobAnalysisSection'

vi.mock('@/api/jobAnalysis', () => ({
  jobAnalysisApi: { getLatest: vi.fn(), analyze: vi.fn() },
}))

function renderSection() {
  return render(<JobAnalysisSection jobId={1} />)
}

const baseAnalysis: JobAnalysis = {
  id: 1,
  jobPostingId: 1,
  resumeId: 1,
  status: 'SUCCESS',
  modelUsed: 'test-model',
  promptVersion: 'v1',
  technicalScore: 66.67,
  coverageRate: 100,
  experienceEligibility: 'MISSING',
  educationEligibility: null,
  languageEligibility: null,
  outdated: false,
  errorMessage: null,
  inputTokens: 500,
  outputTokens: 300,
  createdAt: new Date().toISOString(),
  disclaimer: 'Not a hiring probability or guarantee.',
  requirements: [
    {
      id: 1,
      category: 'SKILL',
      name: 'Java',
      description: 'Backend development in Java',
      importance: 'MANDATORY',
      minimumLevel: '5+ years',
      matchStatus: 'MET',
      sourceEvidence: '5+ years of Java required',
      userEvidence: '5 years of Java experience',
      weight: 2,
    },
    {
      id: 2,
      category: 'EXPERIENCE',
      name: '3+ years backend experience',
      description: 'Minimum professional backend experience',
      importance: 'MANDATORY',
      minimumLevel: '3 years',
      matchStatus: 'MISSING',
      sourceEvidence: 'At least 3 years required',
      userEvidence: null,
      weight: 2,
    },
  ],
}

describe('JobAnalysisSection', () => {
  it('shows an empty state with an Analyze with AI action when there is no analysis yet', async () => {
    vi.mocked(jobAnalysisApi.getLatest).mockRejectedValue(new ApiError(404, 'No AI analysis yet'))

    renderSection()

    expect(await screen.findByText('No AI analysis yet')).toBeInTheDocument()
    expect(screen.getByText('Analyze with AI')).toBeInTheDocument()
  })

  it('renders the technical score, coverage rate and eligibility once an analysis exists', async () => {
    vi.mocked(jobAnalysisApi.getLatest).mockResolvedValue(baseAnalysis)

    renderSection()

    expect(await screen.findByText('66.67%')).toBeInTheDocument()
    expect(screen.getByText('100%')).toBeInTheDocument()
    expect(screen.getByText('Not a hiring probability or guarantee.')).toBeInTheDocument()
    expect(screen.getAllByText('MISSING').length).toBeGreaterThan(0)
    expect(screen.getByText('Re-analyze')).toBeInTheDocument()
  })

  it('shows an unmet mandatory experience requirement explicitly as "Not Met", independent of the technical score', async () => {
    vi.mocked(jobAnalysisApi.getLatest).mockResolvedValue(baseAnalysis)

    renderSection()

    // experienceEligibility: 'MISSING' must read as an unambiguous eligibility gate, not the
    // generic per-requirement "MISSING" badge text.
    expect(await screen.findByText('Not Met')).toBeInTheDocument()
    // The Technical Match Score is unaffected by this mandatory-experience gate.
    expect(screen.getByText('66.67%')).toBeInTheDocument()
  })

  it('shows an outdated warning banner when the stored analysis is stale', async () => {
    vi.mocked(jobAnalysisApi.getLatest).mockResolvedValue({ ...baseAnalysis, outdated: true })

    renderSection()

    expect(await screen.findByText(/This analysis is outdated/)).toBeInTheDocument()
  })

  it('shows a friendly message when the AI is not configured', async () => {
    vi.mocked(jobAnalysisApi.getLatest).mockRejectedValue(new ApiError(503, 'AI service is not configured'))

    renderSection()

    expect(
      await screen.findByText(
        'AI is not configured yet. Set OPENROUTER_API_KEY and OPENROUTER_MODEL on the backend to enable this feature.',
      ),
    ).toBeInTheDocument()
  })
})
