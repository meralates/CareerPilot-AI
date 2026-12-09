import { createContext, useContext, useEffect, useState, type ReactNode } from 'react'
import { apiFetch, clearStoredToken, getStoredToken, setStoredToken, UNAUTHORIZED_EVENT } from '@/lib/apiClient'

export interface AuthUser {
  id: number
  email: string
  firstName: string
  lastName: string
}

interface AuthResponse {
  token: string
  tokenType: string
  expiresInSeconds: number
  user: AuthUser
}

export interface RegisterInput {
  firstName: string
  lastName: string
  email: string
  password: string
}

interface AuthContextValue {
  isAuthenticated: boolean
  login: (email: string, password: string) => Promise<void>
  register: (input: RegisterInput) => Promise<void>
  logout: () => void
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [isAuthenticated, setIsAuthenticated] = useState(() => getStoredToken() !== null)

  useEffect(() => {
    const onUnauthorized = () => setIsAuthenticated(false)
    window.addEventListener(UNAUTHORIZED_EVENT, onUnauthorized)
    return () => window.removeEventListener(UNAUTHORIZED_EVENT, onUnauthorized)
  }, [])

  async function login(email: string, password: string) {
    const response = await apiFetch<AuthResponse>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    })
    setStoredToken(response.token)
    setIsAuthenticated(true)
  }

  async function register(input: RegisterInput) {
    const response = await apiFetch<AuthResponse>('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify(input),
    })
    setStoredToken(response.token)
    setIsAuthenticated(true)
  }

  function logout() {
    clearStoredToken()
    setIsAuthenticated(false)
  }

  return (
    <AuthContext.Provider value={{ isAuthenticated, login, register, logout }}>
      {children}
    </AuthContext.Provider>
  )
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext)
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider')
  }
  return context
}
