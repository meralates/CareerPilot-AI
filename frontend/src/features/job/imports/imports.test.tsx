import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { jobImportApi } from '@/api/jobImport'
import type { SmartImportPreview } from '@/api/types'
import { DiscoveryPanel } from './DiscoveryPanel'
import { SmartImportPanel } from './SmartImportPanel'

vi.mock('@/api/jobImport', () => ({
  jobImportApi: {
    extract: vi.fn(),
    saveSmart: vi.fn(),
    bulkPreview: vi.fn(),
    bulkCommit: vi.fn(),
    downloadSample: vi.fn(),
    discoveryStatus: vi.fn(),
    discoverySearch: vi.fn(),
    discoverySave: vi.fn(),
    history: vi.fn(),
    runSelected: vi.fn(),
  },
}))

const preview: SmartImportPreview = {
  company: 'Acme',
  position: 'Backend Engineer',
  location: null,
  workMode: null,
  employmentType: null,
  seniority: null,
  experienceRequirements: null,
  deadline: null,
  technicalRequirements: ['Java', 'Spring'],
  source: null,
  url: null,
  fullText: 'original text',
  missingFields: ['location', 'workMode'],
  warnings: [],
  duplicateJobId: null,
  cached: false,
  modelUsed: 'm',
}

describe('SmartImportPanel', () => {
  beforeEach(() => vi.clearAllMocks())

  it('shows missing fields and saves without analysis', async () => {
    vi.mocked(jobImportApi.extract).mockResolvedValue(preview)
    vi.mocked(jobImportApi.saveSmart).mockResolvedValue({ job: { id: 5 } as never, analysis: null, analysisError: null })
    const onSaved = vi.fn()
    render(
      <MemoryRouter>
        <SmartImportPanel onSaved={onSaved} />
      </MemoryRouter>,
    )
    fireEvent.change(screen.getByLabelText('Job posting text'), { target: { value: 'Backend engineer at Acme, Java and Spring.' } })
    fireEvent.click(screen.getByRole('button', { name: /Extract with AI/ }))
    expect(await screen.findByText('location')).toBeInTheDocument()
    expect(screen.getByLabelText('Company')).toHaveValue('Acme')
    fireEvent.click(screen.getByRole('button', { name: 'Save Job' }))
    await waitFor(() => expect(jobImportApi.saveSmart).toHaveBeenCalled())
    expect(vi.mocked(jobImportApi.saveSmart).mock.calls[0][1]).toBe(false)
    expect(vi.mocked(jobImportApi.saveSmart).mock.calls[0][0].technicalRequirements).toEqual(['Java', 'Spring'])
  })

  it('requires company and position to be filled before saving', async () => {
    vi.mocked(jobImportApi.extract).mockResolvedValue({ ...preview, company: null })
    render(
      <MemoryRouter>
        <SmartImportPanel onSaved={vi.fn()} />
      </MemoryRouter>,
    )
    fireEvent.change(screen.getByLabelText('Job posting text'), { target: { value: 'Backend engineer, Java and Spring.' } })
    fireEvent.click(screen.getByRole('button', { name: /Extract with AI/ }))
    fireEvent.click(await screen.findByRole('button', { name: 'Save & Analyze' }))
    expect(await screen.findByText('Company and position are required before saving.')).toBeInTheDocument()
    expect(jobImportApi.saveSmart).not.toHaveBeenCalled()
  })
})

describe('DiscoveryPanel', () => {
  it('explains the source and offers save to My Jobs', async () => {
    vi.mocked(jobImportApi.discoveryStatus).mockResolvedValue({ enabled: true, provider: 'Arbeitnow', note: 'LinkedIn is not supported.' })
    vi.mocked(jobImportApi.discoverySearch).mockResolvedValue([
      { job: { externalId: 'x1', company: 'Foo', title: 'Dev', location: 'Berlin', remote: true, employmentType: null, url: 'u', description: 'd', tags: [], postedAt: null }, alreadySaved: false },
    ])
    vi.mocked(jobImportApi.discoverySave).mockResolvedValue({} as never)
    render(<DiscoveryPanel onSaved={vi.fn()} />)
    expect(await screen.findByText(/LinkedIn is not supported/)).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: /Search/ }))
    fireEvent.click(await screen.findByRole('button', { name: 'Save to My Jobs' }))
    expect(await screen.findByText('In My Jobs')).toBeInTheDocument()
  })
})
