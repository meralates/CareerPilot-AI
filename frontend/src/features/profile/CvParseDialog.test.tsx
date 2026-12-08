import { render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { cvParseApi } from '@/api/cvParse'
import type { Resume, ResumeParseResult } from '@/api/types'
import { ToastProvider } from '@/components/ui/toast'
import { ApiError } from '@/lib/apiClient'
import CvParseDialog from './CvParseDialog'

vi.mock('@/api/cvParse', () => ({
  cvParseApi: { parse: vi.fn(), getLatest: vi.fn(), apply: vi.fn() },
}))

const resume: Resume = {
  id: 1,
  type: 'MASTER',
  sourceFileName: 'cv.pdf',
  hasFile: true,
  textExtracted: true,
  extractedText: 'Jane Doe. MIT graduate. Backend Engineer at Acme.',
  version: 1,
  createdAt: new Date().toISOString(),
  updatedAt: new Date().toISOString(),
}

function renderDialog() {
  return render(
    <ToastProvider>
      <CvParseDialog resume={resume} open onOpenChange={vi.fn()} />
    </ToastProvider>,
  )
}

describe('CvParseDialog', () => {
  it('shows a loading state while the AI parse request is in flight', () => {
    vi.mocked(cvParseApi.parse).mockReturnValue(new Promise(() => {}))

    renderDialog()

    expect(screen.getByText('Asking AI to read this CV…')).toBeInTheDocument()
  })

  it('renders an editable preview grouped by category once parsing succeeds', async () => {
    const result: ResumeParseResult = {
      id: 10,
      resumeId: 1,
      status: 'SUCCESS',
      modelUsed: 'test-model',
      promptVersion: 'v1',
      errorMessage: null,
      inputTokens: 100,
      outputTokens: 50,
      createdAt: new Date().toISOString(),
      extractedData: {
        education: [
          { institution: 'MIT', degree: 'BSc', fieldOfStudy: null, startDate: null, endDate: null, description: null },
        ],
        workExperience: [],
        internships: [],
        technicalSkills: [{ name: 'Java', category: 'Language', evidence: '5 years of Java' }],
        projects: [],
        certifications: [],
        languages: [{ name: 'English', proficiency: 'FLUENT' }],
      },
    }
    vi.mocked(cvParseApi.parse).mockResolvedValue(result)

    renderDialog()

    expect(await screen.findByDisplayValue('MIT')).toBeInTheDocument()
    expect(screen.getByText('Education', { exact: false })).toBeInTheDocument()
    expect(screen.getByText('Java')).toBeInTheDocument()
    expect(screen.getByDisplayValue('English')).toBeInTheDocument()
    expect(screen.getByText('Add approved items')).toBeInTheDocument()
  })

  it('shows a friendly message when the AI is not configured', async () => {
    vi.mocked(cvParseApi.parse).mockRejectedValue(new ApiError(503, 'AI service is not configured'))

    renderDialog()

    expect(
      await screen.findByText(
        'AI is not configured yet. Set OPENROUTER_API_KEY and OPENROUTER_MODEL on the backend to enable this feature.',
      ),
    ).toBeInTheDocument()
    expect(screen.getByText('Try again')).toBeInTheDocument()
  })
})
