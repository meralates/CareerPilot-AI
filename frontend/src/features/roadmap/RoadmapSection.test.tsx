import { fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { roadmapApi } from '@/api/roadmap'
import type { Roadmap } from '@/api/types'
import { ApiError } from '@/lib/apiClient'
import { RoadmapSection } from './RoadmapSection'

vi.mock('@/api/roadmap', () => ({
  roadmapApi: { getLatest: vi.fn(), generate: vi.fn(), updateTaskStatus: vi.fn() },
}))

vi.mock('@/api/bulkJobAnalysis', () => ({
  bulkJobAnalysisApi: { candidates: vi.fn().mockResolvedValue([]) },
}))

function renderSection() {
  return render(<RoadmapSection />)
}

const baseRoadmap: Roadmap = {
  id: 1,
  targetRole: 'Senior Backend Engineer',
  horizonMonths: 6,
  status: 'SUCCESS',
  modelUsed: 'test-model',
  promptVersion: 'v1',
  outdated: false,
  errorMessage: null,
  inputTokens: 800,
  outputTokens: 600,
  createdAt: new Date().toISOString(),
  sourceJobPostingIds: [],
  disclaimer: 'Completing it does not count as professional work experience.',
  completedTaskCount: 1,
  totalTaskCount: 2,
  progressPercentage: 50,
  months: [
    {
      monthIndex: 1,
      objective: 'Strengthen Kubernetes fundamentals',
      prioritySkills: ['Kubernetes'],
      technicalSubtopics: ['Deployments'],
      suggestedPortfolioProjects: ['A small microservice'],
      completionCriteria: ['Can explain rollouts'],
      skillGapRationale: 'Profile shows a beginner level',
      completedTaskCount: 1,
      totalTaskCount: 2,
      tasks: [
        {
          id: 10,
          monthIndex: 1,
          description: 'Deploy a sample app',
          status: 'DONE',
          relatedSkillName: 'Kubernetes',
          relatedProjectName: null,
          dueDate: null,
        },
        {
          id: 11,
          monthIndex: 1,
          description: 'Read the autoscaling docs',
          status: 'PENDING',
          relatedSkillName: null,
          relatedProjectName: null,
          dueDate: null,
        },
      ],
    },
  ],
}

describe('RoadmapSection', () => {
  it('shows an empty state with a Generate action when there is no roadmap yet', async () => {
    vi.mocked(roadmapApi.getLatest).mockRejectedValue(new ApiError(404, 'No roadmap generated yet'))

    renderSection()

    expect(await screen.findByText('No career roadmap yet')).toBeInTheDocument()
    expect(screen.getByText('Generate Career Roadmap')).toBeInTheDocument()
  })

  it('renders months, tasks, and overall progress once a roadmap exists', async () => {
    vi.mocked(roadmapApi.getLatest).mockResolvedValue(baseRoadmap)

    renderSection()

    expect(await screen.findByText(/Strengthen Kubernetes fundamentals/)).toBeInTheDocument()
    expect(screen.getByText('Deploy a sample app')).toBeInTheDocument()
    expect(screen.getByText('Read the autoscaling docs')).toBeInTheDocument()
    expect(screen.getByText('1/2 tasks')).toBeInTheDocument()
    expect(screen.getByText(baseRoadmap.disclaimer)).toBeInTheDocument()
    expect(screen.getByText('Re-generate')).toBeInTheDocument()
  })

  it('toggles a task status and refreshes the roadmap with the updated progress', async () => {
    vi.mocked(roadmapApi.getLatest).mockResolvedValue(baseRoadmap)
    vi.mocked(roadmapApi.updateTaskStatus).mockResolvedValue({
      ...baseRoadmap,
      completedTaskCount: 2,
      progressPercentage: 100,
      months: [
        {
          ...baseRoadmap.months[0],
          completedTaskCount: 2,
          tasks: baseRoadmap.months[0].tasks.map((t) => ({ ...t, status: 'DONE' })),
        },
      ],
    })

    renderSection()
    await screen.findByText('Read the autoscaling docs')

    fireEvent.click(screen.getAllByRole('checkbox')[1])

    expect(roadmapApi.updateTaskStatus).toHaveBeenCalledWith(11, 'DONE')
    expect(await screen.findByText('2/2 tasks')).toBeInTheDocument()
  })

  it('shows an outdated warning banner when the stored roadmap is stale', async () => {
    vi.mocked(roadmapApi.getLatest).mockResolvedValue({ ...baseRoadmap, outdated: true })

    renderSection()

    expect(await screen.findByText(/This roadmap is outdated/)).toBeInTheDocument()
  })

  it('shows a friendly message when the AI is not configured', async () => {
    vi.mocked(roadmapApi.getLatest).mockRejectedValue(new ApiError(503, 'AI service is not configured'))

    renderSection()

    expect(
      await screen.findByText(
        'AI is not configured yet. Set OPENROUTER_API_KEY and OPENROUTER_MODEL on the backend to enable this feature.',
      ),
    ).toBeInTheDocument()
  })
})
