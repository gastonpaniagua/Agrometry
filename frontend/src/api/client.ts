import { expireSession, getToken } from '@/auth/session'
import type { Page } from './types'

const PAGE_SIZE = 100

export class ApiError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

export async function apiFetch<T>(path: string, init: RequestInit = {}): Promise<T> {
  const token = getToken()
  const headers = new Headers(init.headers)
  if (token) {
    headers.set('Authorization', `Bearer ${token}`)
  }
  if (init.body) {
    headers.set('Content-Type', 'application/json')
  }

  let response: Response
  try {
    response = await fetch(`/api${path}`, { ...init, headers })
  } catch (error) {
    if (init.signal?.aborted) {
      throw error
    }
    throw new ApiError(0, 'No se pudo conectar con el servidor')
  }

  if (!response.ok) {
    if (response.status === 401 && token) {
      expireSession(token)
    }
    throw new ApiError(response.status, await errorMessage(response))
  }
  return (await response.json()) as T
}

export async function fetchAllPages<T>(path: string, signal?: AbortSignal): Promise<T[]> {
  const items: T[] = []
  const separator = path.includes('?') ? '&' : '?'
  let page = 0
  let totalPages: number
  do {
    const result = await apiFetch<Page<T>>(`${path}${separator}page=${page}&size=${PAGE_SIZE}`, { signal })
    items.push(...result.content)
    totalPages = result.totalPages
    page++
  } while (page < totalPages)
  return items
}

async function errorMessage(response: Response): Promise<string> {
  // El backend responde con ProblemDetail; un proxy caído puede responder sin JSON.
  const problem = (await response.json().catch(() => null)) as { detail?: string } | null
  return problem?.detail ?? 'El servidor no está disponible'
}
