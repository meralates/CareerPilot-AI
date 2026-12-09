import { fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from './App'

// Her uç noktaya "beklenmedik şekilli" (boş nesne) yanıt dönen sahte backend: sayfalar bozuk veriyle
// çökse bile kabuk (sidebar) ayakta kalmalı — beyaz ekran olmamalı.
describe('page-to-page navigation', () => {
  beforeEach(() => {
    localStorage.setItem('careerpilot_token', 'fake')
    window.history.pushState({}, '', '/')
    vi.spyOn(console, 'error').mockImplementation(() => {})
    vi.stubGlobal('fetch', vi.fn(async () => new Response('{}', { status: 200, headers: { 'Content-Type': 'application/json' } })))
  })
  afterEach(() => {
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
    localStorage.clear()
  })

  it('keeps the app shell visible across rapid navigation between every page', async () => {
    render(<App />)
    const labels = ['My Profile', 'Job Management', 'Network Hub', 'Career Development', 'Career Calendar', 'Insights', 'Career Reports', 'Settings', 'Dashboard']
    for (let round = 0; round < 2; round++) {
      for (const label of labels) {
        fireEvent.click((await screen.findAllByRole('link', { name: label }))[0])
        expect(screen.getAllByRole('link', { name: 'Network Hub' }).length).toBeGreaterThan(0)
      }
    }
  }, 20000)
})
