import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/lib/apiClient'
import { StatusChangeDialog } from './StatusChangeDialog'

function renderDialog(status: 'INTERVIEW' | 'REJECTED', onSubmit = vi.fn().mockResolvedValue(undefined), onOpenChange = vi.fn()) {
  render(<StatusChangeDialog open onOpenChange={onOpenChange} status={status} onSubmit={onSubmit} />)
  return { onSubmit, onOpenChange }
}

describe('StatusChangeDialog', () => {
  it('defaults to "My own update" so user changes are never counted as company responses', async () => {
    const { onSubmit, onOpenChange } = renderDialog('REJECTED')
    expect(screen.getByText('Change status to REJECTED')).toBeInTheDocument()
    expect(screen.queryByLabelText(/Interview date and time/)).not.toBeInTheDocument()

    fireEvent.click(screen.getByRole('button', { name: 'Change status' }))

    await waitFor(() => expect(onSubmit).toHaveBeenCalledWith({ notes: undefined, responseSource: 'USER_UPDATE', scheduledAt: undefined }))
    expect(onOpenChange).toHaveBeenCalledWith(false)
  })

  it('converts the Istanbul wall-clock interview time to an instant (no day shift)', async () => {
    const { onSubmit } = renderDialog('INTERVIEW')
    fireEvent.change(screen.getByLabelText(/Interview date and time/), { target: { value: '2027-04-01T00:30' } })
    fireEvent.change(screen.getByLabelText('Notes'), { target: { value: 'Onsite' } })

    fireEvent.click(screen.getByRole('button', { name: 'Change status' }))

    await waitFor(() =>
      expect(onSubmit).toHaveBeenCalledWith({
        notes: 'Onsite',
        responseSource: 'USER_UPDATE',
        scheduledAt: '2027-03-31T21:30:00.000Z',
      }),
    )
  })

  it('shows the API error and stays open when saving fails', async () => {
    const onSubmit = vi.fn().mockRejectedValue(new ApiError(400, 'scheduledAt is only allowed for INTERVIEW status changes'))
    const { onOpenChange } = renderDialog('INTERVIEW', onSubmit)

    fireEvent.click(screen.getByRole('button', { name: 'Change status' }))

    expect(await screen.findByText(/only allowed for INTERVIEW/)).toBeInTheDocument()
    expect(onOpenChange).not.toHaveBeenCalledWith(false)
  })
})
