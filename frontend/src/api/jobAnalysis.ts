import { apiFetch } from '@/lib/apiClient'
import type { JobAnalysis } from './types'

export const jobAnalysisApi = {
  getLatest: (jobId: number) => apiFetch<JobAnalysis>(`/api/jobs/${jobId}/analysis`),

  analyze: (jobId: number, force = false) =>
    apiFetch<JobAnalysis>(`/api/jobs/${jobId}/analysis${force ? '?force=true' : ''}`, {
      method: 'POST',
    }),
}
