import { apiFetch } from '@/lib/apiClient'
import type { Contact } from './types'
import type { JobPosting, JobPostingInput, PagedResponse, WorkMode } from './types'

export interface JobFilters {
  search?: string
  seniority?: string
  workMode?: WorkMode
  page?: number
  size?: number
}

export const jobApi = {
  search: (filters: JobFilters = {}) => {
    const params = new URLSearchParams()
    if (filters.search) params.set('search', filters.search)
    if (filters.seniority) params.set('seniority', filters.seniority)
    if (filters.workMode) params.set('workMode', filters.workMode)
    params.set('page', String(filters.page ?? 0))
    params.set('size', String(filters.size ?? 20))
    return apiFetch<PagedResponse<JobPosting>>(`/api/jobs?${params.toString()}`)
  },
  get: (id: number) => apiFetch<JobPosting>(`/api/jobs/${id}`),
  sameCompanyContacts: (id: number) => apiFetch<Contact[]>(`/api/jobs/${id}/contacts`),
  create: (input: JobPostingInput) =>
    apiFetch<JobPosting>('/api/jobs', { method: 'POST', body: JSON.stringify(input) }),
  update: (id: number, input: JobPostingInput) =>
    apiFetch<JobPosting>(`/api/jobs/${id}`, { method: 'PUT', body: JSON.stringify(input) }),
  remove: (id: number) => apiFetch<void>(`/api/jobs/${id}`, { method: 'DELETE' }),
}
