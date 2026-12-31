import { keepPreviousData, queryOptions } from '@tanstack/react-query'
import { isLive, toInterval, type TimeRange } from '@/lib/timeRange'
import { apiFetch, fetchAllPages } from './client'
import type {
  CurrentUser,
  Establishment,
  Field,
  FleetOverview,
  Machine,
  MachineStatus,
  TelemetrySeries,
  TrackPoint,
} from './types'

const REFRESH_INTERVAL_MS = 5_000
const RANGE_REFRESH_INTERVAL_MS = 15_000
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

export const machineQuery = (id: string) =>
  queryOptions({
    queryKey: ['machines', id],
    queryFn: ({ signal }) => apiFetch<Machine>(`/machines/${encodeURIComponent(id)}`, { signal }),
    staleTime: REFERENCE_DATA_STALE_MS,
  })

export const machineStatusQuery = (id: string) =>
  queryOptions({
    queryKey: ['machines', id, 'status'],
    queryFn: ({ signal }) => apiFetch<MachineStatus>(`/machines/${encodeURIComponent(id)}/status`, { signal }),
    refetchInterval: REFRESH_INTERVAL_MS,
  })

/** Recorrido y serie se piden juntos para que el mapa y los gráficos muestren el mismo período. */
export const machineActivityQuery = (id: string, range: TimeRange) =>
  queryOptions({
    queryKey: ['machines', id, 'activity', range],
    queryFn: async ({ signal }) => {
      const { from, to } = toInterval(range, Date.now())
      const path = `/machines/${encodeURIComponent(id)}`
      const params = new URLSearchParams({ from: from.toISOString(), to: to.toISOString() })
      const [track, series] = await Promise.all([
        apiFetch<TrackPoint[]>(`${path}/track?${params}`, { signal }),
        apiFetch<TelemetrySeries>(`${path}/telemetry/series?${params}`, { signal }),
      ])
      return { from: from.getTime(), to: to.getTime(), track, series }
    },
    refetchInterval: () => (isLive(range, Date.now()) ? RANGE_REFRESH_INTERVAL_MS : false),
    placeholderData: keepPreviousData,
  })
