import { apiFetch } from '@/lib/apiClient'
import type { LearningStatus, Skill, SkillInput } from './types'

export interface SkillFilters {
  category?: string
  currentLevel?: number
  learningStatus?: LearningStatus
}

export const skillApi = {
  list: (filters: SkillFilters = {}) => {
    const params = new URLSearchParams()
    if (filters.category) params.set('category', filters.category)
    if (filters.currentLevel !== undefined) params.set('currentLevel', String(filters.currentLevel))
    if (filters.learningStatus) params.set('learningStatus', filters.learningStatus)
    const query = params.toString()
    return apiFetch<Skill[]>(`/api/skills${query ? `?${query}` : ''}`)
  },
  create: (input: SkillInput) =>
    apiFetch<Skill>('/api/skills', { method: 'POST', body: JSON.stringify(input) }),
  update: (id: number, input: SkillInput) =>
    apiFetch<Skill>(`/api/skills/${id}`, { method: 'PUT', body: JSON.stringify(input) }),
  remove: (id: number) => apiFetch<void>(`/api/skills/${id}`, { method: 'DELETE' }),
}
