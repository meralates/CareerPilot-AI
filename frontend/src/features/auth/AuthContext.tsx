import { createContext, useContext, useState, type ReactNode } from 'react'
import { apiFetch, clearStoredToken, getStoredToken, setStoredToken } from '@/lib/apiClient'

interface LoginResponse {
  token: string
  tokenType: string
  expiresInSeconds: number
}

interface AuthContextValue {
  isAuthenticated: boolean
  login: (username: string, password: string) => Promise<void>
  logout: () => void
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [isAuthenticated, setIsAuthenticated] = useState(() => getStoredToken() !== null)

  async function login(username: string, password: string) {
    const response = await apiFetch<LoginResponse>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ username, password }),
    })
    setStoredToken(response.token)
    setIsAuthenticated(true)
  }

  function logout() {
    clearStoredToken()
    setIsAuthenticated(false)
  }

  return (
    <AuthContext.Provider value={{ isAuthenticated, login, logout }}>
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
