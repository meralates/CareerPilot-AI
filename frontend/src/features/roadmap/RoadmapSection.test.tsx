import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { roadmapsApi } from '@/api/roadmaps'
import type { Roadmap, RoadmapSummary } from '@/api/types'
import { RoadmapSection } from './RoadmapSection'

vi.mock('@/api/roadmaps', () => ({
  roadmapsApi: {
    list: vi.fn(),
    get: vi.fn(),
    createManual: vi.fn(),
    generate: vi.fn(),
    regenerate: vi.fn(),
    update: vi.fn(),
    remove: vi.fn(),
    addTask: vi.fn(),
    addTopic: vi.fn(),
    deleteTopic: vi.fn(),
    updateTask: vi.fn(),
    deleteTask: vi.fn(),
  },
}))
vi.mock('@/api/skill', () => ({ skillApi: { list: vi.fn().mockResolvedValue([]) } }))
vi.mock('@/api/bulkJobAnalysis', () => ({ bulkJobAnalysisApi: { candidates: vi.fn().mockResolvedValue([]) } }))

const summary: RoadmapSummary = {
  id: 1,
  title: 'Backend plan',
  targetRole: 'Senior Backend Engineer',
  origin: 'MANUAL',
  lifecycle: 'ACTIVE',
  horizonMonths: 2,
  startDate: null,
  createdAt: new Date().toISOString(),
  completedTaskCount: 1,
  totalTaskCount: 2,
  progressPercentage: 50,
}

const task = (id: number, description: string, status: 'DONE' | 'PENDING') => ({
  id,
  monthIndex: 1,
  description,
  status,
  relatedSkillName: null,
  relatedProjectName: null,
  dueDate: null,
  topicId: null,
  weekIndex: 1,
  priority: 'MEDIUM' as const,
  notes: null,
  origin: 'MANUAL' as const,
  userModified: false,
  completedAt: null,
})

const roadmap: Roadmap = {
  ...summary,
  weeklyStudyHours: 6,
  personalObjectives: null,
  skillTargets: [],
  status: 'SUCCESS',
  modelUsed: 'manual',
  promptVersion: 'manual',
  outdated: false,
  errorMessage: null,
  inputTokens: null,
  outputTokens: null,
  sourceJobPostingIds: [],
  disclaimer: 'Completing it does not count as professional work experience.',
  months: [
    {
      monthIndex: 1,
      topics: [],
      objective: null,
      prioritySkills: [],
      technicalSubtopics: [],
      suggestedPortfolioProjects: [],
      completionCriteria: [],
      skillGapRationale: '',
      tasks: [task(10, 'Read the Kubernetes docs', 'DONE'), task(11, 'Deploy a sample app', 'PENDING')],
      completedTaskCount: 1,
      totalTaskCount: 2,
    },
  ],
}

describe('RoadmapSection', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.mocked(roadmapsApi.list).mockResolvedValue([summary])
    vi.mocked(roadmapsApi.get).mockResolvedValue(roadmap)
  })

  it('lists roadmaps in history with progress and opens one', async () => {
    render(<RoadmapSection />)
    expect(await screen.findByText('Backend plan')).toBeInTheDocument()
    expect(screen.getByText('1/2 tasks')).toBeInTheDocument()
    fireEvent.click(screen.getByText('Backend plan'))
    expect(await screen.findByText('Read the Kubernetes docs')).toBeInTheDocument()
  })

  it('switches lifecycle tabs', async () => {
    render(<RoadmapSection />)
    await screen.findByText('Backend plan')
    fireEvent.click(screen.getByRole('tab', { name: 'Completed' }))
    await waitFor(() => expect(roadmapsApi.list).toHaveBeenCalledWith('COMPLETED'))
  })

  it('creates a manual roadmap without AI and opens it', async () => {
    vi.mocked(roadmapsApi.createManual).mockResolvedValue(roadmap)
    render(<RoadmapSection />)
    fireEvent.click(await screen.findByRole('button', { name: /New roadmap/ }))
    fireEvent.change(screen.getByLabelText('Roadmap title'), { target: { value: 'Backend plan' } })
    fireEvent.change(screen.getByLabelText('Target role'), { target: { value: 'Senior Backend Engineer' } })
    fireEvent.click(screen.getByRole('button', { name: 'Create Manually' }))
    expect(await screen.findByText('Deploy a sample app')).toBeInTheDocument()
    expect(roadmapsApi.createManual).toHaveBeenCalledWith(expect.objectContaining({ title: 'Backend plan', durationMonths: 3 }))
    expect(roadmapsApi.generate).not.toHaveBeenCalled()
  })

  it('requires title and role before submitting', async () => {
    render(<RoadmapSection />)
    fireEvent.click(await screen.findByRole('button', { name: /New roadmap/ }))
    fireEvent.click(screen.getByRole('button', { name: 'Generate with AI' }))
    expect(await screen.findByText('Title and target role are required.')).toBeInTheDocument()
    expect(roadmapsApi.generate).not.toHaveBeenCalled()
  })

  it('toggles and deletes tasks through the edit API', async () => {
    vi.mocked(roadmapsApi.updateTask).mockResolvedValue(roadmap)
    vi.mocked(roadmapsApi.deleteTask).mockResolvedValue(roadmap)
    render(<RoadmapSection />)
    fireEvent.click(await screen.findByText('Backend plan'))
    fireEvent.click(await screen.findByLabelText('Complete Deploy a sample app'))
    await waitFor(() => expect(roadmapsApi.updateTask).toHaveBeenCalledWith(11, { status: 'DONE' }))
    fireEvent.click(screen.getByLabelText('Delete Deploy a sample app'))
    await waitFor(() => expect(roadmapsApi.deleteTask).toHaveBeenCalledWith(11))
  })

  it('adds a task to a month', async () => {
    vi.mocked(roadmapsApi.addTask).mockResolvedValue(roadmap)
    render(<RoadmapSection />)
    fireEvent.click(await screen.findByText('Backend plan'))
    fireEvent.change(await screen.findByLabelText('New task for month 1'), { target: { value: 'Write notes' } })
    fireEvent.click(screen.getByRole('button', { name: 'Add task' }))
    await waitFor(() => expect(roadmapsApi.addTask).toHaveBeenCalledWith(1, { title: 'Write notes', monthIndex: 1 }))
  })

  it('shows the empty state when there is no roadmap', async () => {
    vi.mocked(roadmapsApi.list).mockResolvedValue([])
    render(<RoadmapSection />)
    expect(await screen.findByText('No active roadmap')).toBeInTheDocument()
  })
})
