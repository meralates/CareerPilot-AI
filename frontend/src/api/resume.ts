import { apiFetch, apiFetchBlob } from '@/lib/apiClient'
import type { Resume, ResumeType } from './types'

export const resumeApi = {
  list: () => apiFetch<Resume[]>('/api/resumes'),

  upload: (type: ResumeType, file: File) => {
    const formData = new FormData()
    formData.append('file', file)
    return apiFetch<Resume>(`/api/resumes?type=${type}`, { method: 'POST', body: formData })
  },

  createFromManualText: (type: ResumeType, extractedText: string) =>
    apiFetch<Resume>('/api/resumes/manual', {
      method: 'POST',
      body: JSON.stringify({ type, extractedText }),
    }),

  updateExtractedText: (id: number, extractedText: string) =>
    apiFetch<Resume>(`/api/resumes/${id}/extracted-text`, {
      method: 'PUT',
      body: JSON.stringify({ extractedText }),
    }),

  downloadFile: (id: number) => apiFetchBlob(`/api/resumes/${id}/file`),

  remove: (id: number) => apiFetch<void>(`/api/resumes/${id}`, { method: 'DELETE' }),
}
