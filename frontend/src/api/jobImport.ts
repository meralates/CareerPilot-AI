import { apiFetch, downloadAuthenticated } from '@/lib/apiClient'
import type {
  AnalysisHistoryEntry,
  AnalyzeSelectedResult,
  BulkCommitResult,
  BulkPreview,
  DiscoveredJob,
  JobPosting,
  JobPostingInput,
  JobAnalysis,
  SmartImportPreview,
} from './types'

export type ImportFormat = 'JSON' | 'CSV'
const post = (body: unknown) => ({ method: 'POST', body: JSON.stringify(body) })

export const jobImportApi = {
  extract: (text: string, url?: string) =>
    apiFetch<SmartImportPreview>('/api/jobs/import/smart/extract', post({ text, url: url || null })),
  saveSmart: (job: JobPostingInput, analyze: boolean) =>
    apiFetch<{ job: JobPosting; analysis: JobAnalysis | null; analysisError: string | null }>(
      '/api/jobs/import/smart/save',
      post({ job, analyze }),
    ),
  bulkPreview: (format: ImportFormat, content: string) =>
    apiFetch<BulkPreview>('/api/jobs/import/preview', post({ format, content })),
  bulkCommit: (format: ImportFormat, content: string, includeDuplicates: boolean) =>
    apiFetch<BulkCommitResult>('/api/jobs/import/commit', post({ format, content, includeDuplicates })),
  downloadSample: (format: ImportFormat) =>
    downloadAuthenticated(`/api/jobs/import/sample?format=${format.toLowerCase()}`, `sample-jobs.${format.toLowerCase()}`),

  discoveryStatus: () => apiFetch<{ enabled: boolean; provider: string; note: string }>('/api/jobs/discovery/status'),
  discoverySearch: (keyword: string, location: string, workMode: string) => {
    const q = new URLSearchParams()
    if (keyword) q.set('keyword', keyword)
    if (location) q.set('location', location)
    if (workMode) q.set('workMode', workMode)
    return apiFetch<{ job: DiscoveredJob; alreadySaved: boolean }[]>(`/api/jobs/discovery/search?${q}`)
  },
  discoverySave: (job: DiscoveredJob) => apiFetch<JobPosting>('/api/jobs/discovery/save', post(job)),

  history: () => apiFetch<AnalysisHistoryEntry[]>('/api/analysis/history'),
  runSelected: (jobPostingIds: number[]) =>
    apiFetch<AnalyzeSelectedResult>('/api/analysis/run-selected', post({ jobPostingIds })),
}
