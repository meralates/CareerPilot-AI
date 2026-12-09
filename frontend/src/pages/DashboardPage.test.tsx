import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { dashboardApi } from '@/api/dashboard'
import { intelligenceApi } from '@/api/intelligence'
import { profileApi } from '@/api/profile'
import type { DashboardData } from '@/api/types'
import DashboardPage from './DashboardPage'

vi.mock('@/api/dashboard', () => ({ dashboardApi: { get: vi.fn() } }))
vi.mock('@/api/profile', () => ({ profileApi: { get: vi.fn() } }))
vi.mock('@/api/intelligence', () => ({ intelligenceApi: { recommendations: vi.fn(), addLearningGoal: vi.fn() } }))
vi.mock('@/api/opportunities', () => ({ opportunitiesApi: { analyze: vi.fn(), get: vi.fn(), save: vi.fn(), track: vi.fn() } }))
vi.mock('@/api/roadmaps', () => ({ roadmapsApi: { createManual: vi.fn() } }))

const EMPTY: DashboardData = {
  overview: {
    totalApplications: 0,
    activeApplications: 0,
    upcomingInterviews: 0,
    pendingFollowUps: 0,
    learningProgress: { inProgressGoals: 0, tasksDone: 0, tasksTotal: 0, percent: null },
  },
  recentApplications: [],
  upcomingDeadlines: [],
  upcomingInterviews: [],
  followUps: [],
  careerGoal: null,
  learningGoals: [],
  roadmap: null,
  recentAnalyses: [],
}

function renderPage() {
  return render(
    <MemoryRouter>
      <DashboardPage />
    </MemoryRouter>,
  )
}

describe('DashboardPage', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    vi.mocked(profileApi.get).mockResolvedValue({ fullName: 'Ada Byron' } as never)
    vi.mocked(intelligenceApi.recommendations).mockResolvedValue({
      scope: { totalPostings: 0, analyzedPostings: 0, currentAnalyses: 0, outdatedExcluded: 0, duplicatesIgnored: 0, minimumRequired: 3, sufficient: false, note: null },
      frequentSkills: [], recurringGaps: [], frequentlyUnmetMandatory: [], learningPriorities: [], targetRoles: [], disclaimer: '',
    })
  })

  it('shows a loading state, then an honest empty state without fake numbers', async () => {
    vi.mocked(dashboardApi.get).mockResolvedValue(EMPTY)
    renderPage()
    expect(screen.getByText(/Loading your dashboard/)).toBeInTheDocument()

    expect(await screen.findByText(/fills in from your real activity/)).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Welcome back, Ada' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'AI Job Analyzer' })).toBeInTheDocument()
    expect(screen.getByText('No applications yet.')).toBeInTheDocument()
    expect(screen.getByText('No interviews scheduled yet.')).toBeInTheDocument()
    expect(screen.getByText('Create your first learning goal.')).toBeInTheDocument()
    // Gerçekten sıfır kayıt: metrikler 0 gösterir, "—" ile gizlenmez
    expect(screen.getByText('Active Learning Goals').parentElement).toHaveTextContent('0')
    expect(screen.getByText('Roadmap Progress').parentElement).toHaveTextContent('0%')
    expect(screen.queryByText('Recommended Next Actions')).not.toBeInTheDocument()
  })

  it('renders real metrics, links, roadmap progress and next actions', async () => {
    vi.mocked(dashboardApi.get).mockResolvedValue({
      ...EMPTY,
      careerGoal: 'Staff Engineer',
      overview: {
        totalApplications: 12,
        activeApplications: 5,
        upcomingInterviews: 1,
        pendingFollowUps: 2,
        learningProgress: { inProgressGoals: 1, tasksDone: 1, tasksTotal: 3, percent: 33 },
      },
      recentApplications: [
        { applicationId: 1, jobPostingId: 7, company: 'Acme', position: 'Backend Engineer', status: 'INTERVIEW', appliedDate: null, createdAt: '2027-01-01T00:00:00Z' },
      ],
      upcomingDeadlines: [{ jobPostingId: 8, company: 'Globex', position: 'SRE', deadline: '2027-02-01', daysLeft: 2 }],
      upcomingInterviews: [{ applicationId: 1, jobPostingId: 7, company: 'Acme', position: 'Backend Engineer', date: '2027-02-03', time: '10:30:00' }],
      followUps: [{ contactId: 4, contactName: 'Ada Lovelace', company: 'X', followUpDate: '2027-01-20', overdue: true }],
      learningGoals: [{ skillId: 2, name: 'Kubernetes', currentLevel: 2, targetLevel: 4, learningGoal: null, targetDate: null }],
      roadmap: { roadmapId: 1, targetRole: 'Staff Engineer', horizonMonths: 6, tasksDone: 1, tasksTotal: 3, percent: 33, outdated: false },
      recentAnalyses: [{ analysisId: 9, jobPostingId: 7, company: 'Acme', position: 'Backend Engineer', technicalScore: 72.5, createdAt: '2027-01-02T00:00:00Z' }],
    })
    renderPage()

    expect(await screen.findByText('Staff Engineer', { selector: 'span' })).toBeInTheDocument()
    expect(screen.getByText('Active Applications').parentElement).toHaveTextContent('5')
    expect(screen.getByText('33%')).toBeInTheDocument()
    expect(screen.getByText('1 of 3 tasks done')).toBeInTheDocument()
    expect(screen.getByRole('progressbar', { name: 'Roadmap progress' })).toHaveAttribute('aria-valuenow', '33')
    expect(screen.getByRole('link', { name: 'Ada LovelaceX' })).toHaveAttribute('href', '/network/4')
    expect(screen.getByText('Overdue')).toBeInTheDocument()
    expect(screen.getByText('Technical score 72.5')).toBeInTheDocument()
    expect(screen.getByText('Recommended Next Actions')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /Follow up with Ada Lovelace/ })).toBeInTheDocument()
    for (const label of ['Add Job', 'Add Contact', 'Update Skills', 'View Career Roadmap', 'View Calendar']) {
      expect(screen.getByRole('link', { name: label })).toBeInTheDocument()
    }
  })

  it('orders the dashboard around the career assistant: analyzer, recommendations, analyses, actions, schedule, stats', async () => {
    vi.mocked(dashboardApi.get).mockResolvedValue({
      ...EMPTY,
      recentAnalyses: [{ analysisId: 9, jobPostingId: 7, company: 'Acme', position: 'Backend Engineer', technicalScore: 72.5, createdAt: '2027-01-02T00:00:00Z', saved: false }],
      upcomingInterviews: [{ applicationId: 1, jobPostingId: 7, company: 'Acme', position: 'Backend Engineer', date: '2027-02-03', time: '10:30:00' }],
      followUps: [{ contactId: 4, contactName: 'Ada Lovelace', company: 'X', followUpDate: '2027-01-20', overdue: true }],
    })
    renderPage()
    await screen.findByText('Not saved')
    const order = ['AI Job Analyzer', 'Personalized Career Recommendations', 'Recent Job Analyses', 'Recommended Next Actions', 'Upcoming Interviews', 'Upcoming Deadlines']
    const headings = screen.getAllByRole('heading', { level: 2 }).map((h) => h.textContent ?? '')
    const positions = order.map((name) => headings.findIndex((h) => h.includes(name)))
    expect(positions.every((p) => p >= 0)).toBe(true)
    expect([...positions].sort((a, b) => a - b)).toEqual(positions)
    const stats = screen.getByLabelText('Application statistics')
    const analyzer = screen.getByRole('heading', { name: 'AI Job Analyzer' })
    expect(analyzer.compareDocumentPosition(stats) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
  })

  it('shows an error state when loading fails', async () => {
    vi.mocked(dashboardApi.get).mockRejectedValue(new Error('boom'))
    renderPage()
    expect(await screen.findByRole('alert')).toHaveTextContent('Failed to load the dashboard.')
  })
})
