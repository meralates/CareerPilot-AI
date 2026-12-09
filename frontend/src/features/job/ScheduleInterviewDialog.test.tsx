import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { ScheduleInterviewDialog } from './ScheduleInterviewDialog'

describe('ScheduleInterviewDialog', () => {
  it('prefills the existing time in Istanbul wall-clock and can clear it', async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined)
    render(<ScheduleInterviewDialog open onOpenChange={vi.fn()} scheduledAt="2027-03-31T21:30:00Z" onSubmit={onSubmit} />)

    expect(screen.getByLabelText('Istanbul time')).toHaveValue('2027-04-01T00:30')
    fireEvent.click(screen.getByRole('button', { name: 'Clear date' }))

    await waitFor(() => expect(onSubmit).toHaveBeenCalledWith(null))
  })

  it('saves a new time as an instant; Save is disabled until a value exists', async () => {
    const onSubmit = vi.fn().mockResolvedValue(undefined)
    render(<ScheduleInterviewDialog open onOpenChange={vi.fn()} scheduledAt={null} onSubmit={onSubmit} />)

    expect(screen.queryByRole('button', { name: 'Clear date' })).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Save' })).toBeDisabled()

    fireEvent.change(screen.getByLabelText('Istanbul time'), { target: { value: '2027-12-31T23:59' } })
    fireEvent.click(screen.getByRole('button', { name: 'Save' }))

    await waitFor(() => expect(onSubmit).toHaveBeenCalledWith('2027-12-31T20:59:00.000Z'))
  })
})
