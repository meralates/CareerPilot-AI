import { apiFetch } from '@/lib/apiClient'
import type { Roadmap, RoadmapTaskStatus } from './types'

export const roadmapApi = {
  getLatest: () => apiFetch<Roadmap>('/api/roadmap'),

  generate: (jobPostingIds: number[], force = false) =>
    apiFetch<Roadmap>(`/api/roadmap${force ? '?force=true' : ''}`, {
      method: 'POST',
      body: JSON.stringify({ jobPostingIds }),
    }),

  updateTaskStatus: (taskId: number, status: RoadmapTaskStatus) =>
    apiFetch<Roadmap>(`/api/roadmap/tasks/${taskId}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status }),
    }),
}
