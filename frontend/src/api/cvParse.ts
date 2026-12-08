import { apiFetch } from '@/lib/apiClient'
import type { ApplyParseRequest, ApplyParseResult, ResumeParseResult } from './types'

export const cvParseApi = {
  parse: (resumeId: number, force = false) =>
    apiFetch<ResumeParseResult>(`/api/resumes/${resumeId}/parse${force ? '?force=true' : ''}`, {
      method: 'POST',
    }),

  getLatest: (resumeId: number) => apiFetch<ResumeParseResult>(`/api/resumes/${resumeId}/parse/latest`),

  apply: (resumeId: number, parseResultId: number, payload: ApplyParseRequest) =>
    apiFetch<ApplyParseResult>(`/api/resumes/${resumeId}/parse/${parseResultId}/apply`, {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
}
