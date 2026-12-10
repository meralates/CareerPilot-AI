import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { settingsApi } from '@/api/settings'
import SettingsPage from './SettingsPage'

vi.mock('@/api/settings', () => ({
  settingsApi: { account: vi.fn(), getAi: vi.fn(), saveAi: vi.fn(), changePassword: vi.fn() },
}))
vi.mock('@/features/auth/AuthContext', () => ({ useAuth: () => ({ logout: vi.fn() }) }))

describe('SettingsPage', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    vi.mocked(settingsApi.account).mockResolvedValue({ id: 1, email: 'jane@example.test', firstName: 'Jane', lastName: 'Doe' })
    vi.mocked(settingsApi.getAi).mockResolvedValue({ analysisLanguage: 'ENGLISH', analysisDetail: 'CONCISE' })
  })

  const renderPage = () =>
    render(
      <MemoryRouter>
        <SettingsPage />
      </MemoryRouter>,
    )

  it('shows the account and persists AI preferences', async () => {
    vi.mocked(settingsApi.saveAi).mockImplementation(async (s) => s)
    renderPage()
    expect(await screen.findByText('jane@example.test')).toBeInTheDocument()
    for (const title of ['Account & Security', 'AI Preferences', 'Privacy & Data', 'About CareerPilot AI', 'Session']) {
      expect(screen.getByRole('heading', { name: title })).toBeInTheDocument()
    }

    fireEvent.click(await screen.findByRole('radio', { name: 'Turkish' }))

    await waitFor(() => expect(settingsApi.saveAi).toHaveBeenCalledWith({ analysisLanguage: 'TURKISH', analysisDetail: 'CONCISE' }))
  })

  it('validates the new password before calling the server and stores the new token', async () => {
    vi.mocked(settingsApi.changePassword).mockResolvedValue({ token: 'fresh-token' })
    renderPage()
    expect(screen.queryByLabelText('Current password')).not.toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: 'Change password' }))
    fireEvent.change(screen.getByLabelText('Current password'), { target: { value: 'OldPassw0rd' } })
    fireEvent.change(screen.getByLabelText('New password'), { target: { value: 'NewPassw0rd' } })
    fireEvent.change(screen.getByLabelText('Confirm new password'), { target: { value: 'Different1' } })
    fireEvent.click(screen.getByRole('button', { name: 'Change password' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('do not match')
    expect(settingsApi.changePassword).not.toHaveBeenCalled()

    fireEvent.change(screen.getByLabelText('Confirm new password'), { target: { value: 'NewPassw0rd' } })
    fireEvent.click(screen.getByRole('button', { name: 'Change password' }))
    await waitFor(() => expect(localStorage.getItem('careerpilot_token')).toBe('fresh-token'))
    localStorage.clear()
  })
})
