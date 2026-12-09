import { apiFetch } from '@/lib/apiClient'
import type { Roadmap, RoadmapLifecycle, RoadmapParams, RoadmapSummary, TaskPatch, TaskPriority } from './types'

const json = (body: unknown) => ({ body: JSON.stringify(body) })

export const roadmapsApi = {
  list: (lifecycle?: RoadmapLifecycle) =>
    apiFetch<RoadmapSummary[]>(`/api/roadmaps${lifecycle ? `?lifecycle=${lifecycle}` : ''}`),
  get: (id: number) => apiFetch<Roadmap>(`/api/roadmaps/${id}`),
  createManual: (params: RoadmapParams) => apiFetch<Roadmap>('/api/roadmaps', { method: 'POST', ...json(params) }),
  generate: (params: RoadmapParams, force = false) =>
    apiFetch<Roadmap>(`/api/roadmaps/generate${force ? '?force=true' : ''}`, { method: 'POST', ...json(params) }),
  regenerate: (id: number) =>
    apiFetch<Roadmap>(`/api/roadmaps/${id}/regenerate`, { method: 'POST', ...json({ confirmReplaceUntouched: true }) }),
  update: (id: number, patch: { title?: string; targetRole?: string; lifecycle?: RoadmapLifecycle; personalObjectives?: string }) =>
    apiFetch<Roadmap>(`/api/roadmaps/${id}`, { method: 'PATCH', ...json(patch) }),
  remove: (id: number) => apiFetch<void>(`/api/roadmaps/${id}`, { method: 'DELETE' }),
  addSkill: (id: number, skill: { skillId?: number; skillName?: string; desiredLevel?: number }) =>
    apiFetch<Roadmap>(`/api/roadmaps/${id}/skills`, { method: 'POST', ...json(skill) }),
  removeSkill: (id: number, targetId: number) => apiFetch<Roadmap>(`/api/roadmaps/${id}/skills/${targetId}`, { method: 'DELETE' }),
  addTopic: (id: number, topic: { monthIndex: number; title: string; priority?: TaskPriority }) =>
    apiFetch<Roadmap>(`/api/roadmaps/${id}/topics`, { method: 'POST', ...json(topic) }),
  deleteTopic: (topicId: number) => apiFetch<Roadmap>(`/api/roadmaps/topics/${topicId}`, { method: 'DELETE' }),
  addTask: (
    id: number,
    task: { title: string; monthIndex: number; weekIndex?: number; priority?: TaskPriority; topicId?: number; skillName?: string },
  ) => apiFetch<Roadmap>(`/api/roadmaps/${id}/tasks`, { method: 'POST', ...json(task) }),
  updateTask: (taskId: number, patch: TaskPatch) =>
    apiFetch<Roadmap>(`/api/roadmaps/tasks/${taskId}`, { method: 'PATCH', ...json(patch) }),
  deleteTask: (taskId: number) => apiFetch<Roadmap>(`/api/roadmaps/tasks/${taskId}`, { method: 'DELETE' }),
}
