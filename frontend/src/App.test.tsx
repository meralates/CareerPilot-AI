import { render, screen } from '@testing-library/react'
import { beforeEach, describe, expect, it } from 'vitest'
import App from './App'

describe('App', () => {
  beforeEach(() => {
    localStorage.clear()
    window.history.pushState({}, '', '/')
  })

  it('redirects an unauthenticated visitor to the login page', async () => {
    render(<App />)

    expect(await screen.findByText('Sign in to continue')).toBeInTheDocument()
  })

  it('renders the dashboard shell once a token is already stored', async () => {
    localStorage.setItem('careerpilot_token', 'fake-token-for-test')

    render(<App />)

    expect(await screen.findByRole('heading', { name: /Welcome back/ })).toBeInTheDocument()
    expect(screen.getByText('Network Hub')).toBeInTheDocument()
  })
})
