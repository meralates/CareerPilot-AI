import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/lib/apiClient'
import type { CalendarEventDetail } from '@/api/types'
import { EventFormDialog } from './EventFormDialog'

vi.mock('@/api/job', () => ({ jobApi: { search: vi.fn().mockResolvedValue({ items: [] }) } }))
vi.mock('@/api/network', () => ({ contactApi: { search: vi.fn().mockResolvedValue([]) } }))

describe('EventFormDialog', () => {
  beforeEach(() => vi.clearAllMocks())

  it('creates a manual event with the selected default date and trimmed title', async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined)
    render(<EventFormDialog open onOpenChange={vi.fn()} defaultDate="2027-05-12" onSubmit={onSubmit} />)

    expect(screen.getByRole('button', { name: 'Save event' })).toBeDisabled() // başlık boşken kaydedilemez
    fireEvent.change(screen.getByLabelText('Title'), { target: { value: '  Portfolio review ' } })
    fireEvent.change(screen.getByLabelText(/Time/), { target: { value: '14:30' } })
    fireEvent.click(screen.getByRole('button', { name: 'Save event' }))

    await waitFor(() =>
      expect(onSubmit).toHaveBeenCalledWith({
        title: 'Portfolio review',
        eventType: 'PERSONAL',
        date: '2027-05-12',
        time: '14:30',
        description: null,
        jobPostingId: null,
        contactId: null,
      }),
    )
  })

  it('prefills an existing event for editing and shows save errors', async () => {
    const existing: CalendarEventDetail = {
      id: 3, title: 'Old title', eventType: 'LEARNING_DEADLINE', date: '2027-09-01',
      time: '09:00:00', description: 'Fictional', jobPostingId: 0, contactId: 0,
    }
    const onSubmit = vi.fn().mockRejectedValue(new ApiError(400, 'Job posting not found: 99'))
    render(<EventFormDialog open onOpenChange={vi.fn()} event={existing} defaultDate="2027-01-01" onSubmit={onSubmit} />)

    expect(screen.getByText('Edit event')).toBeInTheDocument()
    expect(screen.getByLabelText('Title')).toHaveValue('Old title')
    expect(screen.getByLabelText('Date')).toHaveValue('2027-09-01')
    expect(screen.getByLabelText(/Time/)).toHaveValue('09:00')

    fireEvent.click(screen.getByRole('button', { name: 'Save event' }))
    expect(await screen.findByText('Job posting not found: 99')).toBeInTheDocument()
  })
})
