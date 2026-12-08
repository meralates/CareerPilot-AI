import { apiFetch } from '@/lib/apiClient'
import type { CvOptimization } from './types'

export const cvOptimizationApi = {
  getLatest: (jobId: number, resumeId: number) =>
    apiFetch<CvOptimization>(`/api/jobs/${jobId}/cv-optimization?resumeId=${resumeId}`),

  analyze: (jobId: number, resumeId: number, force = false) =>
    apiFetch<CvOptimization>(
      `/api/jobs/${jobId}/cv-optimization?resumeId=${resumeId}${force ? '&force=true' : ''}`,
      { method: 'POST' },
    ),
}
