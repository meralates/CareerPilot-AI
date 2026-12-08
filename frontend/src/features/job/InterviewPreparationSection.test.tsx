import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { interviewPreparationApi } from '@/api/interviewPreparation'
import type { InterviewPreparation } from '@/api/types'
import { ApiError } from '@/lib/apiClient'
import { InterviewPreparationSection } from './InterviewPreparationSection'

vi.mock('@/api/interviewPreparation', () => ({
  interviewPreparationApi: { getLatest: vi.fn(), analyze: vi.fn() },
}))

function renderSection() {
  return render(<InterviewPreparationSection jobId={1} />)
}

const basePreparation: InterviewPreparation = {
  id: 1,
  jobPostingId: 1,
  status: 'SUCCESS',
  modelUsed: 'test-model',
  promptVersion: 'v1',
  outdated: false,
  errorMessage: null,
  inputTokens: 400,
  outputTokens: 300,
  createdAt: new Date().toISOString(),
  disclaimer: 'Not a question bank, answer scoring, or a live interview simulation.',
  topics: [
    {
      topic: 'Kubernetes in production',
      subtopics: ['Deployments', 'Autoscaling'],
      priority: 'HIGH',
      reason: 'The posting requires container orchestration experience',
      keyPoints: ['Explain rollout strategy'],
      relevantProjects: ['CareerPilot AI'],
      skillGap: 'No production Kubernetes experience in profile',
    },
    {
      topic: 'Java backend fundamentals',
      subtopics: [],
      priority: 'MEDIUM',
      reason: 'Already well covered but likely to come up',
      keyPoints: ['Describe a past backend design decision'],
      relevantProjects: [],
      skillGap: null,
    },
  ],
}

describe('InterviewPreparationSection', () => {
  it('shows an empty state with a Generate action when there is no preparation yet', async () => {
    vi.mocked(interviewPreparationApi.getLatest).mockRejectedValue(new ApiError(404, 'No interview preparation yet'))

    renderSection()

    expect(await screen.findByText('No interview preparation yet')).toBeInTheDocument()
    expect(screen.getByText('Generate Interview Preparation')).toBeInTheDocument()
  })

  it('renders study topics sorted by priority with gaps and relevant projects', async () => {
    vi.mocked(interviewPreparationApi.getLatest).mockResolvedValue(basePreparation)

    renderSection()

    expect(await screen.findByText('Kubernetes in production')).toBeInTheDocument()
    expect(screen.getByText('Java backend fundamentals')).toBeInTheDocument()
    expect(screen.getByText('No production Kubernetes experience in profile')).toBeInTheDocument()
    expect(screen.getByText(/CareerPilot AI/)).toBeInTheDocument()
    expect(screen.getByText(basePreparation.disclaimer)).toBeInTheDocument()
    expect(screen.getByText('Re-generate')).toBeInTheDocument()
  })

  it('shows an outdated warning banner when the stored preparation is stale', async () => {
    vi.mocked(interviewPreparationApi.getLatest).mockResolvedValue({ ...basePreparation, outdated: true })

    renderSection()

    expect(await screen.findByText(/This preparation guide is outdated/)).toBeInTheDocument()
  })

  it('shows a friendly message when the AI is not configured', async () => {
    vi.mocked(interviewPreparationApi.getLatest).mockRejectedValue(new ApiError(503, 'AI service is not configured'))

    renderSection()

    expect(
      await screen.findByText(
        'AI is not configured yet. Set OPENROUTER_API_KEY and OPENROUTER_MODEL on the backend to enable this feature.',
      ),
    ).toBeInTheDocument()
  })
})
