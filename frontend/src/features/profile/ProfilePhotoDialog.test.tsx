import { fireEvent, render, screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import type { Profile } from '@/api/types'
import { ToastProvider } from '@/components/ui/toast'
import ProfilePhotoDialog from './ProfilePhotoDialog'

vi.mock('@/api/profile', () => ({ profileApi: { photo: vi.fn(), uploadPhoto: vi.fn(), removePhoto: vi.fn() } }))

const profile = { id: 1, fullName: 'Ada Byron', hasPhoto: false, updatedAt: 'x' } as Profile

function setup() {
  render(
    <ToastProvider>
      <ProfilePhotoDialog profile={profile} open onOpenChange={() => {}} onChanged={() => {}} />
    </ToastProvider>,
  )
  return screen.getByLabelText('Choose a photo') as HTMLInputElement
}

describe('ProfilePhotoDialog', () => {
  it('rejects unsupported file types', () => {
    const input = setup()
    fireEvent.change(input, { target: { files: [new File(['x'], 'a.gif', { type: 'image/gif' })] } })
    expect(screen.getByRole('alert')).toHaveTextContent('Only JPEG and PNG')
    expect(screen.getByRole('button', { name: 'Save photo' })).toBeDisabled()
  })

  it('rejects photos over 2 MB', () => {
    const input = setup()
    const big = new File([new Uint8Array(2 * 1024 * 1024 + 1)], 'big.png', { type: 'image/png' })
    fireEvent.change(input, { target: { files: [big] } })
    expect(screen.getByRole('alert')).toHaveTextContent('2 MB or smaller')
  })
})
