import { apiFetch } from '@/lib/apiClient'
import type { ApplicationSource, ApplicationStatus, InsightsData } from './types'

export interface InsightsFilters {
  from?: string
  to?: string
  status?: ApplicationStatus
  source?: ApplicationSource
  targetRole?: string
}

export const insightsApi = {
  get: (filters: InsightsFilters = {}) => {
    const params = new URLSearchParams()
    if (filters.from) params.set('from', filters.from)
    if (filters.to) params.set('to', filters.to)
    if (filters.status) params.set('status', filters.status)
    if (filters.source) params.set('source', filters.source)
    if (filters.targetRole) params.set('targetRole', filters.targetRole)
    const query = params.toString()
    return apiFetch<InsightsData>(`/api/insights${query ? `?${query}` : ''}`)
  },
}
