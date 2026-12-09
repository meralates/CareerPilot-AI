import { apiFetch } from '@/lib/apiClient'
import type { Opportunity } from './types'

export interface SaveResult {
  jobPostingId: number
  saved: boolean
  applicationId: number | null
}

export const opportunitiesApi = {
  analyze: (input: { url?: string; text?: string; force?: boolean }) =>
    apiFetch<Opportunity>('/api/opportunities/analyze', {
      method: 'POST',
      body: JSON.stringify({ url: input.url || null, text: input.text || null, force: input.force ?? false }),
    }),
  get: (jobPostingId: number) => apiFetch<Opportunity>(`/api/opportunities/${jobPostingId}`),
  save: (jobPostingId: number) => apiFetch<SaveResult>(`/api/opportunities/${jobPostingId}/save`, { method: 'POST' }),
  track: (jobPostingId: number) => apiFetch<SaveResult>(`/api/opportunities/${jobPostingId}/track`, { method: 'POST' }),
}
