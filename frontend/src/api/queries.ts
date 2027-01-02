import { infiniteQueryOptions, keepPreviousData, queryOptions } from '@tanstack/react-query'
import { isLive, toInterval, type TimeRange } from '@/lib/timeRange'
import { apiFetch, fetchAllPages } from './client'
import type {
  Alert,
  AlertRule,
  CurrentUser,
  Establishment,
  Field,
  FleetOverview,
  Machine,
  MachineStatus,
  MaintenancePlan,
  MaintenanceRecord,
  Operator,
  Page,
  TelemetrySeries,
  TrackPoint,
  UsageReport,
  WorkOrder,
} from './types'

const REFRESH_INTERVAL_MS = 5_000
const RANGE_REFRESH_INTERVAL_MS = 15_000
const MAINTENANCE_REFRESH_INTERVAL_MS = 60_000
const ORDERS_REFRESH_INTERVAL_MS = 30_000
const REPORT_REFRESH_INTERVAL_MS = 60_000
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

export const machinesQuery = queryOptions({
  queryKey: ['machines'],
  queryFn: ({ signal }) => fetchAllPages<Machine>('/machines', signal),
  staleTime: REFERENCE_DATA_STALE_MS,
})

export const operatorsQuery = queryOptions({
  queryKey: ['operators'],
  queryFn: ({ signal }) => fetchAllPages<Operator>('/operators', signal),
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

export const activeAlertsQuery = queryOptions({
  queryKey: ['alerts', 'active'],
  queryFn: ({ signal }) => fetchAllPages<Alert>('/alerts?status=ACTIVA', signal),
  refetchInterval: REFRESH_INTERVAL_MS,
})

export const resolvedAlertsQuery = infiniteQueryOptions({
  queryKey: ['alerts', 'resolved'],
  queryFn: ({ pageParam, signal }) =>
    apiFetch<Page<Alert>>(`/alerts?status=RESUELTA&page=${pageParam}`, { signal }),
  initialPageParam: 0,
  getNextPageParam: ({ page, totalPages }) => (page + 1 < totalPages ? page + 1 : undefined),
})

/** Sin máquina, son las reglas generales de la organización. */
export const alertRulesQuery = (machineId: string) =>
  queryOptions({
    queryKey: ['alert-rules', machineId],
    queryFn: ({ signal }) =>
      apiFetch<AlertRule[]>(machineId ? `/alert-rules?machineId=${encodeURIComponent(machineId)}` : '/alert-rules', {
        signal,
      }),
  })

/** Vienen ordenados del más urgente al menos urgente. */
export const maintenancePlansQuery = queryOptions({
  queryKey: ['maintenance', 'plans'],
  queryFn: ({ signal }) => apiFetch<MaintenancePlan[]>('/maintenance/plans', { signal }),
  refetchInterval: MAINTENANCE_REFRESH_INTERVAL_MS,
})

/** Sin máquina, son los servicios de toda la flota. */
export const maintenanceRecordsQuery = (machineId: string) =>
  infiniteQueryOptions({
    queryKey: ['maintenance', 'records', machineId],
    queryFn: ({ pageParam, signal }) => {
      const params = new URLSearchParams({ page: String(pageParam), ...(machineId && { machineId }) })
      return apiFetch<Page<MaintenanceRecord>>(`/maintenance/records?${params}`, { signal })
    },
    initialPageParam: 0,
    getNextPageParam: ({ page, totalPages }) => (page + 1 < totalPages ? page + 1 : undefined),
  })

/** Pendientes, en curso y pausadas, por fecha prevista. */
export const openWorkOrdersQuery = queryOptions({
  queryKey: ['work-orders', 'open'],
  queryFn: ({ signal }) => fetchAllPages<WorkOrder>('/work-orders?status=PENDIENTE,EN_CURSO,PAUSADA', signal),
  refetchInterval: ORDERS_REFRESH_INTERVAL_MS,
})

export const finishedWorkOrdersQuery = infiniteQueryOptions({
  queryKey: ['work-orders', 'finished'],
  queryFn: ({ pageParam, signal }) =>
    apiFetch<Page<WorkOrder>>(`/work-orders?status=TERMINADA&page=${pageParam}`, { signal }),
  initialPageParam: 0,
  getNextPageParam: ({ page, totalPages }) => (page + 1 < totalPages ? page + 1 : undefined),
})

/** Días locales, ambos incluidos. El backend actualiza el resumen cada minuto. */
export const usageReportQuery = (from: string, to: string) =>
  queryOptions({
    queryKey: ['analytics', 'usage', from, to],
    queryFn: ({ signal }) =>
      apiFetch<UsageReport>(`/analytics/usage?${new URLSearchParams({ from, to })}`, { signal }),
    refetchInterval: REPORT_REFRESH_INTERVAL_MS,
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
