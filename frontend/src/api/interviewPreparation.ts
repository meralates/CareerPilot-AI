import { apiFetch } from '@/lib/apiClient'
import type { InterviewPreparation } from './types'

export const interviewPreparationApi = {
  getLatest: (jobId: number) => apiFetch<InterviewPreparation>(`/api/jobs/${jobId}/interview-preparation`),

  analyze: (jobId: number, force = false) =>
    apiFetch<InterviewPreparation>(`/api/jobs/${jobId}/interview-preparation${force ? '?force=true' : ''}`, {
      method: 'POST',
    }),
}
