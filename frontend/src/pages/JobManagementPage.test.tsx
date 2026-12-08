import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it, vi } from 'vitest'
import { jobApi } from '@/api/job'
import { ToastProvider } from '@/components/ui/toast'
import JobManagementPage from './JobManagementPage'

function renderPage() {
  return render(
    <MemoryRouter>
      <ToastProvider>
        <JobManagementPage />
      </ToastProvider>
    </MemoryRouter>,
  )
}

vi.mock('@/api/job', () => ({
  jobApi: { search: vi.fn(), create: vi.fn(), remove: vi.fn() },
}))

describe('JobManagementPage', () => {
  it('shows an empty state when there are no job postings', async () => {
    vi.mocked(jobApi.search).mockResolvedValue({ items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 })

    renderPage()

    expect(await screen.findByText('No job postings yet')).toBeInTheDocument()
  })

  it('lists job postings once loaded', async () => {
    vi.mocked(jobApi.search).mockResolvedValue({
      items: [
        {
          id: 1,
          company: 'Globex',
          position: 'Backend Engineer',
          seniority: 'Mid',
          location: 'Remote',
          workMode: 'REMOTE',
          url: null,
          fullText: '...',
          salary: null,
          deadline: null,
          createdAt: new Date().toISOString(),
        },
      ],
      page: 0,
      size: 20,
      totalElements: 1,
      totalPages: 1,
    })

    renderPage()

    expect(await screen.findByText('Globex')).toBeInTheDocument()
    expect(screen.getByText('Backend Engineer')).toBeInTheDocument()
  })
})
