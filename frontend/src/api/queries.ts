import { queryOptions } from '@tanstack/react-query'
import { apiFetch, fetchAllPages } from './client'
import type { CurrentUser, Establishment, Field, FleetOverview } from './types'

const REFRESH_INTERVAL_MS = 5_000
const REFERENCE_DATA_STALE_MS = 5 * 60_000

export const currentUserQuery = queryOptions({
  queryKey: ['me'],
  queryFn: ({ signal }) => apiFetch<CurrentUser>('/auth/me', { signal }),
  staleTime: REFERENCE_DATA_STALE_MS,
})

export const fleetOverviewQuery = queryOptions({
  queryKey: ['fleet', 'overview'],
  queryFn: ({ signal }) => apiFetch<FleetOverview>('/fleet/overview', { signal }),
  refetchInterval: REFRESH_INTERVAL_MS,
})

export const fieldsQuery = queryOptions({
  queryKey: ['fields'],
  queryFn: ({ signal }) => fetchAllPages<Field>('/fields', signal),
  staleTime: REFERENCE_DATA_STALE_MS,
})

export const establishmentsQuery = queryOptions({
  queryKey: ['establishments'],
  queryFn: ({ signal }) => fetchAllPages<Establishment>('/establishments', signal),
  staleTime: REFERENCE_DATA_STALE_MS,
})
