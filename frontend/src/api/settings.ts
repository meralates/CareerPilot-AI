import { apiFetch } from '@/lib/apiClient'
import type { AuthUser } from '@/features/auth/AuthContext'

export interface AiSettings {
  analysisLanguage: 'ENGLISH' | 'TURKISH'
  analysisDetail: 'CONCISE' | 'DETAILED'
}

export const settingsApi = {
  account: () => apiFetch<AuthUser>('/api/auth/me'),
  getAi: () => apiFetch<AiSettings>('/api/settings/ai'),
  saveAi: (settings: AiSettings) =>
    apiFetch<AiSettings>('/api/settings/ai', { method: 'PUT', body: JSON.stringify(settings) }),
  /** Returns a new token: every previously issued session becomes invalid. */
  changePassword: (currentPassword: string, newPassword: string) =>
    apiFetch<{ token: string }>('/api/settings/password', {
      method: 'PUT',
      body: JSON.stringify({ currentPassword, newPassword }),
    }),
}
