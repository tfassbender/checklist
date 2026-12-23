import { createContext, useState, useEffect, ReactNode, useCallback } from 'react'
import { AuthResponse } from '../types'
import * as api from '../services/api'
import {
  clearSession,
  renewSessionIfOld,
  restoreSession,
  saveSession,
} from '../services/session'

interface AuthContextType {
  isAuthenticated: boolean
  isLoading: boolean
  /** The server rejected the token, so the user has to log in again. */
  sessionExpired: boolean
  username: string | null
  login: (username: string, password: string) => Promise<void>
  register: (username: string, password: string) => Promise<void>
  logout: () => void
  logoutAll: () => Promise<void>
}

export const AuthContext = createContext<AuthContextType | undefined>(undefined)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [isLoading, setIsLoading] = useState(true)
  const [sessionExpired, setSessionExpired] = useState(false)
  const [username, setUsername] = useState<string | null>(null)

  const logout = useCallback(() => {
    clearSession()
    setUsername(null)
  }, [])

  useEffect(() => {
    api.setUnauthorizedHandler(() => {
      logout()
      setSessionExpired(true)
    })
    setUsername(restoreSession())
    setIsLoading(false)
    renewSessionIfOld()

    const handleVisibilityChange = () => {
      if (document.visibilityState === 'visible') renewSessionIfOld()
    }
    document.addEventListener('visibilitychange', handleVisibilityChange)
    return () =>
      document.removeEventListener('visibilitychange', handleVisibilityChange)
  }, [logout])

  const handleAuthSuccess = useCallback((response: AuthResponse) => {
    saveSession(response)
    setSessionExpired(false)
    setUsername(response.username)
  }, [])

  const login = useCallback(async (username: string, password: string) => {
    handleAuthSuccess(await api.login({ username, password }))
  }, [handleAuthSuccess])

  const register = useCallback(async (username: string, password: string) => {
    handleAuthSuccess(await api.register({ username, password }))
  }, [handleAuthSuccess])

  const logoutAll = useCallback(async () => {
    await api.logoutAll()
    logout()
  }, [logout])

  return (
    <AuthContext.Provider
      value={{
        isAuthenticated: username !== null,
        isLoading,
        sessionExpired,
        username,
        login,
        register,
        logout,
        logoutAll,
      }}
    >
      {children}
    </AuthContext.Provider>
  )
}
