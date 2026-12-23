import { AuthResponse } from '../types'
import * as api from './api'

const TOKEN_KEY = 'checklist-token'
const USERNAME_KEY = 'checklist-username'

const RENEW_AFTER_MS = 24 * 60 * 60 * 1000

/** Restores the login of the last visit. Returns the username, or null if nobody is logged in. */
export function restoreSession(): string | null {
  const token = localStorage.getItem(TOKEN_KEY)
  const username = localStorage.getItem(USERNAME_KEY)
  if (!token || !username) return null
  api.setAuthToken(token)
  return username
}

export function saveSession(response: AuthResponse) {
  localStorage.setItem(TOKEN_KEY, response.token)
  localStorage.setItem(USERNAME_KEY, response.username)
  api.setAuthToken(response.token)
}

export function clearSession() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USERNAME_KEY)
  api.setAuthToken(null)
}

/**
 * Replaces the token by a fresh one if it is older than a day, so users who visit regularly
 * never have to log in again.
 */
export async function renewSessionIfOld(): Promise<void> {
  const token = api.getAuthToken()
  if (!token || Date.now() - issuedAt(token) < RENEW_AFTER_MS) return
  try {
    const response = await api.refreshToken()
    // the user may have logged out (or in again) while the request was running
    if (api.getAuthToken() === token) saveSession(response)
  } catch (err) {
    // The old token stays valid (a rejected one is handled by api.ts), so just try again next time.
    console.warn('Failed to renew the login:', err)
  }
}

/** When the token was created, in ms. The payload of a JWT is base64url-encoded JSON. */
function issuedAt(token: string): number {
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    return JSON.parse(atob(payload)).iat * 1000
  } catch {
    return 0
  }
}
