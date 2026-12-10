import { fireEvent, render, screen } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { skillApi } from '@/api/skill'
import type { Skill } from '@/api/types'
import { ToastProvider } from '@/components/ui/toast'
import SkillsTab from './SkillsTab'

vi.mock('@/api/skill', () => ({
  skillApi: { list: vi.fn(), create: vi.fn(), update: vi.fn(), remove: vi.fn(), saveLearningGoal: vi.fn(), removeLearningGoal: vi.fn(), importSkills: vi.fn() },
}))

const base = { category: 'Framework', targetLevel: 3, learningStatus: 'NOT_STARTED', notes: null, learningGoal: null, targetDate: null, resources: [], relatedProjects: [] }
const skills = [
  { ...base, id: 1, name: 'Spring Boot', currentLevel: 3, learningGoalActive: false },
  { ...base, id: 2, name: 'Kubernetes', currentLevel: 0, learningGoalActive: true, learningStatus: 'IN_PROGRESS', targetLevel: 2 },
] as Skill[]

describe('SkillsTab', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    vi.mocked(skillApi.list).mockResolvedValue(skills)
  })

  it('separates the skill inventory from learning goals', async () => {
    render(
      <ToastProvider>
        <SkillsTab />
      </ToastProvider>,
    )
    expect(await screen.findByText('Spring Boot')).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: /My Skills \(2\)/ })).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: /Learning Goals \(1\)/ })).toBeInTheDocument()
    // Only the non-goal skill offers "Create Learning Goal"
    expect(screen.getAllByRole('button', { name: 'Create Learning Goal' })).toHaveLength(1)
    expect(screen.getByRole('button', { name: 'Import Skills' })).toBeInTheDocument()

    fireEvent.mouseDown(screen.getByRole('tab', { name: /Learning Goals/ }), { button: 0 })
    expect(await screen.findByText('Level 0 → target 2')).toBeInTheDocument()
  })

  const renderTab = () =>
    render(
      <ToastProvider>
        <SkillsTab />
      </ToastProvider>,
    )

  it.each([
    ['an empty object', {}],
    ['null', null],
    ['no body', undefined],
    ['a wrapper object', { items: skills }],
  ])('shows an error instead of crashing when the API returns %s', async (_, response) => {
    vi.mocked(skillApi.list).mockResolvedValue(response as unknown as Skill[])
    renderTab()

    expect(await screen.findByRole('alert')).toHaveTextContent('Failed to load data.')
    expect(screen.queryByText('Loading skills…')).not.toBeInTheDocument()
    expect(screen.queryByText('No skills yet')).not.toBeInTheDocument()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  it('shows loading, then the error message when the request fails', async () => {
    vi.mocked(skillApi.list).mockRejectedValue(new Error('network'))
    renderTab()

    expect(screen.getByText('Loading skills…')).toBeInTheDocument()
    expect(await screen.findByRole('alert')).toHaveTextContent('Failed to load data.')
    expect(screen.queryByText('Loading skills…')).not.toBeInTheDocument()
  })

  it('shows the empty state for an empty list', async () => {
    vi.mocked(skillApi.list).mockResolvedValue([])
    renderTab()

    expect(await screen.findByText('No skills yet')).toBeInTheDocument()
    expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  })

  it('skips malformed rows and tolerates missing optional lists', async () => {
    vi.mocked(skillApi.list).mockResolvedValue([null, {}, { id: 7, name: 'Go' }] as unknown as Skill[])
    renderTab()

    expect(await screen.findByText('Go')).toBeInTheDocument()
    expect(screen.getByRole('tab', { name: /My Skills \(1\)/ })).toBeInTheDocument()
    expect(screen.getByText('0/5')).toBeInTheDocument()
  })
})
