import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it, vi } from 'vitest'
import { intelligenceApi, reportsApi } from '@/api/intelligence'
import { ToastProvider } from '@/components/ui/toast'
import CareerReportsPage from '@/pages/CareerReportsPage'
import { MarketSkillGapTab } from './MarketSkillGapTab'
import { RejectionAnalysisTab } from './RejectionAnalysisTab'

vi.mock('@/api/intelligence', () => ({
  intelligenceApi: { skillGap: vi.fn(), rejections: vi.fn(), addLearningGoal: vi.fn(), saveFeedback: vi.fn() },
  reportsApi: { list: vi.fn(), get: vi.fn(), generate: vi.fn(), remove: vi.fn() },
}))
vi.mock('@/api/roadmaps', () => ({ roadmapsApi: { list: vi.fn().mockResolvedValue([]), addSkill: vi.fn() } }))
vi.mock('@/features/insights/Charts', async (orig) => ({
  ...(await orig<object>()),
  HorizontalBars: ({ label }: { label: string }) => <div>{label}</div>,
}))

describe('MarketSkillGapTab', () => {
  it('shows coverage, data source and unknown levels without treating them as zero', async () => {
    vi.mocked(intelligenceApi.skillGap).mockResolvedValue({
      coverage: { totalJobs: 4, analyzedJobs: 2, notAnalyzedJobs: 2, outdatedJobs: 0, coverageRate: 50, dataSource: 'Based on 2 analyzed postings you saved.' },
      skills: [
        { name: 'Kubernetes', occurrenceCount: 2, frequencyPercent: 100, mandatoryCount: 2, preferredCount: 0, unspecifiedCount: 0, metCount: 0, partialCount: 0, missingCount: 2, unverifiedCount: 0, classification: 'MISSING', userLevel: null, skillId: null, inInventory: false, learningGoal: false, priorityScore: 6 },
      ],
      priorities: [],
      targetRole: { targetRole: null, matchingJobs: 0, analyzedMatchingJobs: 0, averageTechnicalScore: null, note: null },
      byPosition: [],
      bySeniority: [],
      insufficientData: false,
      note: null,
      disclaimer: 'Not representative of the whole market.',
    } as never)
    render(
      <ToastProvider>
        <MarketSkillGapTab />
      </ToastProvider>,
    )
    expect(await screen.findByText('Based on 2 analyzed postings you saved.')).toBeInTheDocument()
    expect(screen.getByText('Not representative of the whole market.')).toBeInTheDocument()
    expect(screen.getByText('Unknown')).toBeInTheDocument()
    expect(screen.getByText('Missing')).toBeInTheDocument()
  })
})

describe('RejectionAnalysisTab', () => {
  it('keeps stated reasons and inferred mismatches in separate sections', async () => {
    vi.mocked(intelligenceApi.rejections).mockResolvedValue({
      submittedCount: 5, rejectedCount: 2, noResponseCount: 3, reasonNotRecordedCount: 1,
      statedReasons: [{ reason: 'SALARY_MISMATCH', count: 1 }],
      companyFeedback: [], possibleMismatches: [{ name: 'Docker', category: 'TECH', count: 2, mandatoryCount: 2 }],
      rejectedWithAnalysisCount: 2, recurringSkillGaps: [],
      statedReasonsNote: 'Only reasons you recorded.', inferredNote: 'Inferred from analyses.',
    } as never)
    render(<RejectionAnalysisTab />)
    expect(await screen.findByText('Reasons stated by companies')).toBeInTheDocument()
    expect(screen.getByText(/Possible mismatches \(inferred/)).toBeInTheDocument()
    expect(screen.getByText('Not counted as rejections')).toBeInTheDocument()
  })
})

describe('CareerReportsPage', () => {
  it('does not call the AI on open and lists history', async () => {
    vi.mocked(reportsApi.list).mockResolvedValue([{ id: 1, generatedAt: new Date().toISOString(), modelUsed: 'm', analyzedJobs: 3, submittedApplications: 2 }])
    render(
      <MemoryRouter>
        <CareerReportsPage />
      </MemoryRouter>,
    )
    expect(await screen.findByText(/3 analyzed jobs/)).toBeInTheDocument()
    expect(reportsApi.generate).not.toHaveBeenCalled()
  })
})
