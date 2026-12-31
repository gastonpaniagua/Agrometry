import { vi } from 'vitest'

export interface StubResponse {
  status?: number
  body: unknown
}

/** Responde por ruta exacta, sin contar los parámetros. */
export function stubApi(routes: Record<string, StubResponse>) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async (input: string) => {
      const path = input.split('?')[0]
      const route = routes[path]
      if (!route) {
        throw new Error(`Ruta sin respuesta simulada: ${path}`)
      }
      return new Response(JSON.stringify(route.body), {
        status: route.status ?? 200,
        headers: { 'Content-Type': 'application/json' },
      })
    }),
  )
}

export const pageOf = <T,>(...content: T[]) => ({
  content,
  page: 0,
  size: 100,
  totalElements: content.length,
  totalPages: 1,
})
