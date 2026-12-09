import { apiFetch } from '@/lib/apiClient'
import type { LearningStatus, Skill, SkillInput } from './types'

export interface SkillFilters {
  category?: string
  currentLevel?: number
  learningStatus?: LearningStatus
}

export interface SkillImportResult {
  accepted: { row: number; skill: SkillInput }[]
  errors: { row: number; field: string; message: string }[]
  importedCount: number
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
  importSkills: (json: string, preview: boolean, rows?: number[]) =>
    apiFetch<SkillImportResult>(`/api/skills/import?preview=${preview}`, {
      method: 'POST', body: JSON.stringify({ json, rows }),
    }),
  create: (input: SkillInput) =>
    apiFetch<Skill>('/api/skills', { method: 'POST', body: JSON.stringify(input) }),
  update: (id: number, input: SkillInput) =>
    apiFetch<Skill>(`/api/skills/${id}`, { method: 'PUT', body: JSON.stringify(input) }),
  remove: (id: number) => apiFetch<void>(`/api/skills/${id}`, { method: 'DELETE' }),
}
