import { apiFetch } from '@/lib/apiClient'
import type {
  Category,
  Contact,
  ContactInput,
  Interaction,
  InteractionInput,
  Referral,
  ReferralInput,
} from './types'

export const categoryApi = {
  list: () => apiFetch<Category[]>('/api/categories'),
  create: (name: string) =>
    apiFetch<Category>('/api/categories', { method: 'POST', body: JSON.stringify({ name }) }),
  remove: (id: number) => apiFetch<void>(`/api/categories/${id}`, { method: 'DELETE' }),
}

export interface ContactFilters {
  search?: string
  categoryId?: number
}

export const contactApi = {
  search: (filters: ContactFilters = {}) => {
    const params = new URLSearchParams()
    if (filters.search) params.set('search', filters.search)
    if (filters.categoryId) params.set('categoryId', String(filters.categoryId))
    const query = params.toString()
    return apiFetch<Contact[]>(`/api/contacts${query ? `?${query}` : ''}`)
  },
  get: (id: number) => apiFetch<Contact>(`/api/contacts/${id}`),
  create: (input: ContactInput) =>
    apiFetch<Contact>('/api/contacts', { method: 'POST', body: JSON.stringify(input) }),
  update: (id: number, input: ContactInput) =>
    apiFetch<Contact>(`/api/contacts/${id}`, { method: 'PUT', body: JSON.stringify(input) }),
  remove: (id: number) => apiFetch<void>(`/api/contacts/${id}`, { method: 'DELETE' }),
}

export const interactionApi = {
  list: (contactId: number) => apiFetch<Interaction[]>(`/api/contacts/${contactId}/interactions`),
  create: (contactId: number, input: InteractionInput) =>
    apiFetch<Interaction>(`/api/contacts/${contactId}/interactions`, {
      method: 'POST',
      body: JSON.stringify(input),
    }),
  remove: (contactId: number, id: number) =>
    apiFetch<void>(`/api/contacts/${contactId}/interactions/${id}`, { method: 'DELETE' }),
}

export const referralApi = {
  list: (contactId: number) => apiFetch<Referral[]>(`/api/contacts/${contactId}/referrals`),
  create: (contactId: number, input: ReferralInput) =>
    apiFetch<Referral>(`/api/contacts/${contactId}/referrals`, {
      method: 'POST',
      body: JSON.stringify(input),
    }),
  remove: (contactId: number, id: number) =>
    apiFetch<void>(`/api/contacts/${contactId}/referrals/${id}`, { method: 'DELETE' }),
}
