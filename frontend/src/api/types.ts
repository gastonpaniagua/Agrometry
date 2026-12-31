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

export interface FleetOverview {
  totalMachines: number
  neverConnected: number
  byConnectivity: Record<Connectivity, number>
  byOperationalStatus: Record<OperationalStatus, number>
  machines: MachineStatus[]
}
