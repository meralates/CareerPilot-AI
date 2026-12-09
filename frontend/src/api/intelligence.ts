import { apiFetch } from '@/lib/apiClient'
import type { CareerRecommendations, CareerReport, CareerReportSummary, RejectionAnalysis, RejectionReason, Skill, SkillGap } from './types'

export const intelligenceApi = {
  skillGap: (role?: string, seniority?: string) => {
    const q = new URLSearchParams()
    if (role) q.set('role', role)
    if (seniority) q.set('seniority', seniority)
    return apiFetch<SkillGap>(`/api/insights/skill-gap?${q}`)
  },
  addLearningGoal: (skillName: string, targetLevel?: number) =>
    apiFetch<Skill>('/api/insights/skill-gap/learning-goal', { method: 'POST', body: JSON.stringify({ skillName, targetLevel }) }),
  recommendations: () => apiFetch<CareerRecommendations>('/api/insights/recommendations'),
  rejections: () => apiFetch<RejectionAnalysis>('/api/insights/rejections'),
  saveFeedback: (applicationId: number, rejectionReason: RejectionReason | null, companyFeedback: string) =>
    apiFetch<unknown>(`/api/applications/${applicationId}/feedback`, {
      method: 'PATCH',
      body: JSON.stringify({ rejectionReason, companyFeedback }),
    }),
}

export const reportsApi = {
  list: () => apiFetch<CareerReportSummary[]>('/api/reports'),
  get: (id: number) => apiFetch<CareerReport>(`/api/reports/${id}`),
  generate: (force = false) => apiFetch<CareerReport>(`/api/reports${force ? '?force=true' : ''}`, { method: 'POST' }),
  remove: (id: number) => apiFetch<void>(`/api/reports/${id}`, { method: 'DELETE' }),
}
