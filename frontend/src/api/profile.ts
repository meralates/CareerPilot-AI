import { apiFetch } from '@/lib/apiClient'
import type { Profile, ProfileUpdateInput } from './types'

export const profileApi = {
  get: () => apiFetch<Profile>('/api/profile'),
  update: (input: ProfileUpdateInput) =>
    apiFetch<Profile>('/api/profile', { method: 'PUT', body: JSON.stringify(input) }),
}
