import { apiFetch } from '@/lib/apiClient'
import type { DashboardData } from './types'

export const dashboardApi = {
  get: () => apiFetch<DashboardData>('/api/dashboard'),
}
