import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it, vi } from 'vitest'
import { categoryApi, contactApi } from '@/api/network'
import { ToastProvider } from '@/components/ui/toast'
import NetworkHubPage from './NetworkHubPage'

function renderPage() {
  return render(
    <MemoryRouter>
      <ToastProvider>
        <NetworkHubPage />
      </ToastProvider>
    </MemoryRouter>,
  )
}

vi.mock('@/api/network', () => ({
  categoryApi: { list: vi.fn() },
  contactApi: { search: vi.fn() },
}))

describe('NetworkHubPage', () => {
  it('shows an empty state when there are no contacts', async () => {
    vi.mocked(categoryApi.list).mockResolvedValue([{ id: 1, name: 'University Alumni' }])
    vi.mocked(contactApi.search).mockResolvedValue([])

    renderPage()

    expect(await screen.findByText('No contacts yet')).toBeInTheDocument()
  })

  it('renders contacts with their categories once loaded', async () => {
    vi.mocked(categoryApi.list).mockResolvedValue([{ id: 1, name: 'University Alumni' }])
    vi.mocked(contactApi.search).mockResolvedValue([
      {
        id: 10,
        fullName: 'Ada Lovelace',
        company: 'Acme',
        title: 'Engineer',
        university: null,
        graduationYear: null,
        linkedinUrl: null,
        email: null,
        phone: null,
        contactStatus: 'NOT_CONTACTED',
        referralStatus: 'NOT_REQUESTED',
        notes: null,
        categories: [{ id: 1, name: 'University Alumni' }],
      },
    ])

    renderPage()

    expect(await screen.findByText('Ada Lovelace')).toBeInTheDocument()
    expect(screen.getByText('University Alumni')).toBeInTheDocument()
  })
})
