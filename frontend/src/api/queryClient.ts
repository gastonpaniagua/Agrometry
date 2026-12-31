import { QueryClient } from '@tanstack/react-query'
import { ApiError } from './client'

export function createQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: {
        retry: (failures, error) => {
          const rejected = error instanceof ApiError && error.status >= 400 && error.status < 500
          return !rejected && failures < 2
        },
      },
    },
  })
}
