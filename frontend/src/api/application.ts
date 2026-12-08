import { apiFetch } from '@/lib/apiClient'
import type { Application, ApplicationInput, ApplicationStatus } from './types'

export const applicationApi = {
  listForJob: (jobPostingId: number) =>
    apiFetch<Application[]>(`/api/applications?jobPostingId=${jobPostingId}`),
  get: (id: number) => apiFetch<Application>(`/api/applications/${id}`),
  create: (input: ApplicationInput) =>
    apiFetch<Application>('/api/applications', { method: 'POST', body: JSON.stringify(input) }),
  update: (id: number, input: ApplicationInput) =>
    apiFetch<Application>(`/api/applications/${id}`, { method: 'PUT', body: JSON.stringify(input) }),
  changeStatus: (id: number, status: ApplicationStatus, notes?: string) =>
    apiFetch<Application>(`/api/applications/${id}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status, notes }),
    }),
  remove: (id: number) => apiFetch<void>(`/api/applications/${id}`, { method: 'DELETE' }),
}
