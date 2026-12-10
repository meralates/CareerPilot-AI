import { apiFetch } from '@/lib/apiClient'
import type { AnalysisHistoryEntry, BulkJobAnalysisResult, JobPostingAnalysisStatus } from './types'

export const analysisHistoryApi = {
  list: () => apiFetch<AnalysisHistoryEntry[]>('/api/analysis/history'),
}

export const bulkJobAnalysisApi = {
  candidates: (search?: string, seniority?: string) => {
    const params = new URLSearchParams()
    if (search) params.set('search', search)
    if (seniority) params.set('seniority', seniority)
    const qs = params.toString()
    return apiFetch<JobPostingAnalysisStatus[]>(`/api/bulk-job-analysis/candidates${qs ? `?${qs}` : ''}`)
  },

  analyze: (jobPostingIds: number[]) =>
    apiFetch<BulkJobAnalysisResult>('/api/bulk-job-analysis', {
      method: 'POST',
      body: JSON.stringify({ jobPostingIds }),
    }),
}
