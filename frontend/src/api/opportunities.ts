import { apiFetch } from '@/lib/apiClient'
import type { Opportunity } from './types'

export interface SaveResult {
  jobPostingId: number
  saved: boolean
  applicationId: number | null
}

export const opportunitiesApi = {
  /** `input` is the single smart field: a job link or the pasted description (the backend tells them apart). */
  analyze: (request: { input: string; force?: boolean }) =>
    apiFetch<Opportunity>('/api/opportunities/analyze', {
      method: 'POST',
      body: JSON.stringify({ input: request.input, force: request.force ?? false }),
    }),
  get: (jobPostingId: number) => apiFetch<Opportunity>(`/api/opportunities/${jobPostingId}`),
  save: (jobPostingId: number) => apiFetch<SaveResult>(`/api/opportunities/${jobPostingId}/save`, { method: 'POST' }),
  track: (jobPostingId: number) => apiFetch<SaveResult>(`/api/opportunities/${jobPostingId}/track`, { method: 'POST' }),
}
