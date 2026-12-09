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
})
