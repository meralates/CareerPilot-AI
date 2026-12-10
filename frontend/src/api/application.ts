import { apiFetch } from '@/lib/apiClient'
import type { Application, ApplicationInput, ApplicationStatus, ResponseSource } from './types'

export interface StatusChangeOptions {
  notes?: string
  responseSource?: ResponseSource
  /** ISO instant; yalnızca INTERVIEW için. */
  scheduledAt?: string | null
}

export const applicationApi = {
  list: () => apiFetch<Application[]>('/api/applications'),
  listForJob: (jobPostingId: number) =>
    apiFetch<Application[]>(`/api/applications?jobPostingId=${jobPostingId}`),
  get: (id: number) => apiFetch<Application>(`/api/applications/${id}`),
  create: (input: ApplicationInput) =>
    apiFetch<Application>('/api/applications', { method: 'POST', body: JSON.stringify(input) }),
  update: (id: number, input: ApplicationInput) =>
    apiFetch<Application>(`/api/applications/${id}`, { method: 'PUT', body: JSON.stringify(input) }),
  changeStatus: (id: number, status: ApplicationStatus, options: StatusChangeOptions = {}) =>
    apiFetch<Application>(`/api/applications/${id}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status, ...options }),
    }),
  scheduleInterview: (id: number, eventId: number, scheduledAt: string | null) =>
    apiFetch<Application>(`/api/applications/${id}/status-events/${eventId}/schedule`, {
      method: 'PATCH',
      body: JSON.stringify({ scheduledAt }),
    }),
  remove: (id: number) => apiFetch<void>(`/api/applications/${id}`, { method: 'DELETE' }),
}
