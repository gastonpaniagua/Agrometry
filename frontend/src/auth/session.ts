import { useSyncExternalStore } from 'react'

export interface Session {
  token: string | null
  expired: boolean
}

const STORAGE_KEY = 'agrometry.token'

let session: Session = { token: sessionStorage.getItem(STORAGE_KEY), expired: false }
const listeners = new Set<() => void>()

function update(next: Session) {
  session = next
  if (next.token) {
    sessionStorage.setItem(STORAGE_KEY, next.token)
  } else {
    sessionStorage.removeItem(STORAGE_KEY)
  }
  listeners.forEach((listener) => listener())
}

export const getToken = () => session.token

export const startSession = (token: string) => update({ token, expired: false })

export const closeSession = () => update({ token: null, expired: false })

/** Ignora el rechazo de un token anterior: puede llegar después de un nuevo ingreso. */
export function expireSession(rejectedToken: string) {
  if (session.token === rejectedToken) {
    update({ token: null, expired: true })
  }
}

export function subscribeToSession(listener: () => void) {
  listeners.add(listener)
  return () => {
    listeners.delete(listener)
  }
}

export const useSession = () => useSyncExternalStore(subscribeToSession, () => session)
