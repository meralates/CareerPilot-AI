import { apiFetch, apiFetchBlob } from '@/lib/apiClient'
import type { CvExportInput, Profile, ProfileUpdateInput } from './types'

export const profileApi = {
  get: () => apiFetch<Profile>('/api/profile'),
  update: (input: ProfileUpdateInput) =>
    apiFetch<Profile>('/api/profile', { method: 'PUT', body: JSON.stringify(input) }),
  photo: () => apiFetchBlob('/api/profile/photo'),
  uploadPhoto: (file: File) => {
    const form = new FormData()
    form.append('file', file)
    return apiFetch<Profile>('/api/profile/photo', { method: 'POST', body: form })
  },
  removePhoto: () => apiFetch<Profile>('/api/profile/photo', { method: 'DELETE' }),
  exportCv: (input: CvExportInput) =>
    apiFetchBlob('/api/profile/export/cv', { method: 'POST', body: JSON.stringify(input) }),
}
