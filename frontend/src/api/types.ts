export type OperationalStatus = 'DETENIDA' | 'RALENTI' | 'TRABAJANDO' | 'EN_TRANSPORTE'

export type Connectivity = 'EN_LINEA' | 'SIN_COMUNICACION'

export type MachineType = 'TRACTOR' | 'HARVESTER' | 'SPRAYER' | 'SEEDER' | 'GRAIN_CART' | 'TRUCK' | 'OTHER'

export interface Page<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface TokenResponse {
  accessToken: string
  tokenType: string
  expiresInSeconds: number
}

export interface CurrentUser {
  id: string
  fullName: string
  email: string
  role: 'ADMIN' | 'FLEET_MANAGER' | 'OPERATOR' | 'TECHNICIAN'
  organizationId: string
  organizationName: string
}

export interface Establishment {
  id: string
  clientName: string
  name: string
  locality: string | null
}

export interface Field {
  id: string
  establishmentId: string
  establishmentName: string
  name: string
  currentCrop: string | null
  areaHectares: number
  /** GeoJSON: posiciones [longitud, latitud]. */
  boundary: { type: 'Polygon'; coordinates: [number, number][][] }
}

export interface TelemetryEvent {
  measuredAt: string
  speedKmh: number | null
}

export interface MachineStatus {
  machineId: string
  machineCode: string
  machineType: MachineType
  operationalStatus: OperationalStatus | null
  operationalStatusMeasuredAt: string | null
  connectivity: Connectivity | null
  lastCommunicationAt: string | null
  location: { latitude: number; longitude: number; measuredAt: string } | null
  lastMeasurement: TelemetryEvent | null
}

export interface Machine {
  id: string
  code: string
  type: MachineType
  brand: string
  model: string
  manufactureYear: number | null
  workingWidthM: number | null
  currentOperator: { operatorName: string } | null
}

export interface TrackPoint {
  /** Los puntos de tramos distintos no se unen: entre ellos faltan datos. */
  segment: number
  measuredAt: string
  latitude: number
  longitude: number
  speedKmh: number | null
  operationalStatus: OperationalStatus | null
}

export interface SeriesPoint {
  start: string
  speedKmh: number | null
  engineRpm: number | null
  engineTemperatureC: number | null
  maxEngineTemperatureC: number | null
  fuelLevelPct: number | null
}

export interface TelemetrySeries {
  intervalSeconds: number
  points: SeriesPoint[]
}

export interface FleetOverview {
  totalMachines: number
  neverConnected: number
  byConnectivity: Record<Connectivity, number>
  byOperationalStatus: Record<OperationalStatus, number>
  machines: MachineStatus[]
}
