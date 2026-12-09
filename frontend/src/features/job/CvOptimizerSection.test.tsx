import { cleanup, render, screen } from '@testing-library/react'
import { beforeAll, describe, expect, it, vi } from 'vitest'
import { cvOptimizationApi } from '@/api/cvOptimization'
import { resumeApi } from '@/api/resume'
import type { CvOptimization, Resume } from '@/api/types'
import { ToastProvider } from '@/components/ui/toast'
import { ApiError } from '@/lib/apiClient'
import { CvOptimizerSection } from './CvOptimizerSection'

vi.mock('@/api/cvOptimization', () => ({
  cvOptimizationApi: { getLatest: vi.fn(), analyze: vi.fn() },
}))

vi.mock('@/api/resume', () => ({
  resumeApi: { list: vi.fn(), upload: vi.fn() },
}))

function renderSection() {
  return render(
    <ToastProvider>
      <CvOptimizerSection jobId={1} />
    </ToastProvider>,
  )
}

const applicationResume: Resume = {
  id: 10,
  type: 'APPLICATION',
  sourceFileName: 'application-cv.pdf',
  hasFile: true,
  textExtracted: true,
  extractedText: 'Worked on backend stuff.',
  version: 1,
  createdAt: new Date().toISOString(),
  updatedAt: new Date().toISOString(),
}

const baseOptimization: CvOptimization = {
  id: 1,
  jobPostingId: 1,
  resumeId: 10,
  status: 'SUCCESS',
  modelUsed: 'test-model',
  promptVersion: 'v1',
  outdated: false,
  errorMessage: null,
  inputTokens: 400,
  outputTokens: 250,
  createdAt: new Date().toISOString(),
  disclaimer: 'Your CV is never changed automatically.',
  recommendations: [
    {
      category: 'SKILL_TO_HIGHLIGHT',
      title: 'Highlight Kubernetes',
      currentPhrasing: null,
      suggestedPhrasing: 'Operated Kubernetes clusters in production',
      rationale: 'The posting asks for container orchestration experience',
      priority: 'HIGH',
      evidence: 'Skill: Kubernetes — level 4/5',
    },
    {
      category: 'WORDING_IMPROVEMENT',
      title: 'Strengthen the summary line',
      currentPhrasing: 'Worked on backend stuff',
      suggestedPhrasing: 'Built and maintained backend services handling production traffic',
      rationale: 'The current phrasing undersells real backend ownership',
      priority: 'MEDIUM',
      evidence: null,
    },
  ],
}

describe('CvOptimizerSection', () => {
  // Kök neden (Sprint 4 kapanış incelemesi): bileşen koşullu olarak Radix Select'i bağlar; jsdom'da bu
  // İLK bağlama ~600-900 ms'lik tek seferlik bir soğuk-başlangıç maliyetidir ve onu ilk kez yapan test
  // (Application CV seçili olan) varsayılan 1 sn'lik findBy sınırına çok yakın kalıyordu; CPU yükü altında
  // aşıyordu. Davranış hatası yok. Maliyet burada, zamanlı hiçbir iddianın dışında BİR KEZ ödenir.
  beforeAll(async () => {
    vi.mocked(resumeApi.list).mockResolvedValue([applicationResume])
    vi.mocked(cvOptimizationApi.getLatest).mockRejectedValue(new ApiError(404, 'No CV optimization yet'))
    renderSection()
    await screen.findByText('No CV optimization yet', undefined, { timeout: 15000 })
    cleanup()
  })

  it('shows an upload prompt when there is no Application CV yet', async () => {
    vi.mocked(resumeApi.list).mockResolvedValue([])

    renderSection()

    expect(await screen.findByText('No Application CV yet')).toBeInTheDocument()
  })

  it('shows an empty state with a Generate action once an Application CV is selected', async () => {
    vi.mocked(resumeApi.list).mockResolvedValue([applicationResume])
    vi.mocked(cvOptimizationApi.getLatest).mockRejectedValue(new ApiError(404, 'No CV optimization yet'))

    renderSection()

    expect(await screen.findByText('No CV optimization yet')).toBeInTheDocument()
    expect(screen.getByText('Generate CV Recommendations')).toBeInTheDocument()
  })

  it('renders recommendations sorted by priority with evidence and suggested phrasing', async () => {
    vi.mocked(resumeApi.list).mockResolvedValue([applicationResume])
    vi.mocked(cvOptimizationApi.getLatest).mockResolvedValue(baseOptimization)

    renderSection()

    expect(await screen.findByText('Highlight Kubernetes')).toBeInTheDocument()
    expect(screen.getByText('Strengthen the summary line')).toBeInTheDocument()
    expect(screen.getByText(/Skill: Kubernetes/)).toBeInTheDocument()
    expect(screen.getByText(baseOptimization.disclaimer)).toBeInTheDocument()
    expect(screen.getByText('Re-analyze')).toBeInTheDocument()
  })

  it('shows an outdated warning banner when the stored optimization is stale', async () => {
    vi.mocked(resumeApi.list).mockResolvedValue([applicationResume])
    vi.mocked(cvOptimizationApi.getLatest).mockResolvedValue({ ...baseOptimization, outdated: true })

    renderSection()

    expect(await screen.findByText(/This optimization is outdated/)).toBeInTheDocument()
  })

  it('shows a friendly message when the AI is not configured', async () => {
    vi.mocked(resumeApi.list).mockResolvedValue([applicationResume])
    vi.mocked(cvOptimizationApi.getLatest).mockRejectedValue(new ApiError(503, 'AI service is not configured'))

    renderSection()

    expect(
      await screen.findByText(
        'AI is not configured yet. Set OPENROUTER_API_KEY and OPENROUTER_MODEL on the backend to enable this feature.',
      ),
    ).toBeInTheDocument()
  })
})
