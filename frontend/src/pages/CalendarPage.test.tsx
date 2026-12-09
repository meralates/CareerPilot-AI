import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { calendarApi } from '@/api/calendar'
import type { CalendarEntry } from '@/api/types'
import { ToastProvider } from '@/components/ui/toast'
import CalendarPage from './CalendarPage'

vi.mock('@/api/calendar', () => ({
  calendarApi: { entries: vi.fn(), upcoming: vi.fn(), getEvent: vi.fn(), createEvent: vi.fn(), updateEvent: vi.fn(), removeEvent: vi.fn() },
}))
vi.mock('@/api/job', () => ({ jobApi: { search: vi.fn().mockResolvedValue({ items: [] }) } }))
vi.mock('@/api/network', () => ({ contactApi: { search: vi.fn().mockResolvedValue([]) } }))

const deadline: CalendarEntry = {
  id: 'deadline-1', source: 'AUTOMATIC', type: 'APPLICATION_DEADLINE', title: 'Deadline: Acme — Dev',
  date: '2027-05-10', time: null, description: null, completed: false,
  link: { type: 'JOB', id: 1, label: 'Acme — Dev' }, manualEventId: null,
}
const interview: CalendarEntry = {
  id: 'interview-2', source: 'AUTOMATIC', type: 'INTERVIEW', title: 'Interview: Acme — Dev',
  date: '2027-05-10', time: '10:00:00', description: null, completed: null,
  link: { type: 'JOB', id: 1, label: 'Acme — Dev' }, manualEventId: null,
}
const manual: CalendarEntry = {
  id: 'manual-3', source: 'MANUAL', type: 'PERSONAL', title: 'Portfolio review',
  date: '2027-05-12', time: null, description: 'Fictional', completed: null, link: null, manualEventId: 3,
}

function renderPage() {
  return render(
    <MemoryRouter>
      <ToastProvider>
        <CalendarPage />
      </ToastProvider>
    </MemoryRouter>,
  )
}

describe('CalendarPage', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(new Date('2027-05-10T09:00:00Z'))
    vi.mocked(calendarApi.entries).mockResolvedValue([deadline, interview, manual])
    vi.mocked(calendarApi.upcoming).mockResolvedValue([interview])
  })
  afterEach(() => vi.useRealTimers())

  it('requests the visible grid range and shows the selected day with links to source records', async () => {
    renderPage()

    expect(await screen.findByText('May 2027')).toBeInTheDocument()
    // 1 Mayıs 2027 Cumartesi -> ızgara Pazartesi 26 Nisan'da başlar, 42 gün sürer
    expect(calendarApi.entries).toHaveBeenCalledWith('2027-04-26', '2027-06-06')

    // Bugün (10 Mayıs) seçili: iki otomatik etkinlik
    const day = await screen.findByRole('heading', { name: /10 May 2027/ })
    const panel = day.closest('section') as HTMLElement
    expect(within(panel).getByText('Deadline: Acme — Dev')).toBeInTheDocument()
    expect(within(panel).getByText('Interview: Acme — Dev')).toBeInTheDocument()
    expect(within(panel).getAllByRole('link', { name: 'Acme — Dev' })[0]).toHaveAttribute('href', '/jobs/1')
    expect(within(panel).queryByLabelText(/Edit/)).not.toBeInTheDocument() // otomatik olaylar düzenlenemez
  })

  it('navigates months, supports Today, and filters by event type', async () => {
    renderPage()
    await screen.findByText('May 2027')

    fireEvent.click(screen.getByRole('button', { name: 'Next month' }))
    expect(await screen.findByText('June 2027')).toBeInTheDocument()
    await waitFor(() => expect(calendarApi.entries).toHaveBeenLastCalledWith('2027-05-31', '2027-07-11'))

    fireEvent.click(screen.getByRole('button', { name: 'Today' }))
    expect(await screen.findByText('May 2027')).toBeInTheDocument()

    fireEvent.click(screen.getByRole('button', { name: 'Interview' })) // filtreyi kapat
    const panel = screen.getByRole('heading', { name: /10 May 2027/ }).closest('section') as HTMLElement
    expect(within(panel).queryByText('Interview: Acme — Dev')).not.toBeInTheDocument()
    expect(within(panel).getByText('Deadline: Acme — Dev')).toBeInTheDocument()
  })

  it('lets the user edit and delete only manual events', async () => {
    vi.mocked(calendarApi.removeEvent).mockResolvedValue(undefined)
    renderPage()
    await screen.findByText('May 2027')

    fireEvent.click(screen.getByRole('gridcell', { name: /2027-05-12/ }))
    const panel = screen.getByRole('heading', { name: /12 May 2027/ }).closest('section') as HTMLElement
    fireEvent.click(within(panel).getByRole('button', { name: 'Delete Portfolio review' }))
    fireEvent.click(await screen.findByRole('button', { name: 'Delete' }))

    await waitFor(() => expect(calendarApi.removeEvent).toHaveBeenCalledWith(3))
  })

  it('shows an error with retry when loading fails', async () => {
    vi.mocked(calendarApi.entries).mockRejectedValueOnce(new Error('boom'))
    renderPage()
    expect(await screen.findByRole('alert')).toHaveTextContent('Failed to load the calendar.')
  })

  it('shows an empty message for a day without events', async () => {
    vi.mocked(calendarApi.entries).mockResolvedValue([])
    vi.mocked(calendarApi.upcoming).mockResolvedValue([])
    renderPage()
    expect(await screen.findByText('Nothing scheduled for this day.')).toBeInTheDocument()
    expect(screen.getByText('No upcoming events in the next 60 days.')).toBeInTheDocument()
  })
})
