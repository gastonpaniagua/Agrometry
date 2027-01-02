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

/** GeoJSON: posiciones [longitud, latitud]. */
export interface FieldBoundary {
  type: 'Polygon'
  coordinates: [number, number][][]
}

export interface Field {
  id: string
  establishmentId: string
  establishmentName: string
  name: string
  currentCrop: string | null
  notes: string | null
  areaHectares: number
  boundary: FieldBoundary
}

export interface TelemetryEvent {
  measuredAt: string
  speedKmh: number | null
  engineTemperatureC: number | null
  fuelLevelPct: number | null
  engineHours: number | null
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
  currentOperator: { operatorId: string; operatorName: string } | null
}

export interface Operator {
  id: string
  /** Usuario con el que ingresa; null si no tiene. */
  userId: string | null
  fullName: string
}

export type WorkTask = 'SIEMBRA' | 'PULVERIZACION' | 'COSECHA' | 'FERTILIZACION' | 'LABRANZA' | 'TRANSPORTE'

export type WorkOrderStatus = 'PENDIENTE' | 'EN_CURSO' | 'PAUSADA' | 'TERMINADA' | 'CANCELADA'

export interface WorkOrder {
  id: string
  task: WorkTask
  crop: string | null
  establishmentId: string
  establishmentName: string
  /** Solo puede faltar en un transporte. */
  fieldId: string | null
  fieldName: string | null
  machineId: string
  machineCode: string
  operatorId: string
  operatorName: string
  /** Fecha sin hora, como "2026-12-30". */
  plannedDate: string | null
  notes: string | null
  status: WorkOrderStatus
  startedAt: string | null
  finishedAt: string | null
  targetHectares: number | null
  /** null si falta el ancho de labor o todavía no se calculó. */
  estimatedHectares: number | null
  progressPct: number | null
  progressUpdatedAt: string | null
}

export type FuelCoverage = 'COMPLETA' | 'PARCIAL' | 'SIN_DATOS'

export interface EngineUsage {
  /** Suma de trabajo, transporte y ralentí. */
  engineHours: number
  workingHours: number
  transportHours: number
  idleHours: number
  /** null si no hubo mediciones; con cobertura parcial, solo lo medido. */
  fuelLiters: number | null
  fuelCoverage: FuelCoverage
}

export interface MachineUsage {
  machineId: string
  machineCode: string
  machineType: MachineType
  usage: EngineUsage
  /** Las de sus órdenes; null si no hay ninguna con hectáreas. */
  estimatedHectares: number | null
  missingWorkingWidth: boolean
  /** Solo con lo consumido en esas órdenes. */
  estimatedLitersPerHectare: number | null
}

export interface UsageReport {
  /** Fechas sin hora, ambas incluidas. */
  from: string
  to: string
  totals: EngineUsage
  machines: MachineUsage[]
}

export type AlertType =
  | 'TEMPERATURA_MOTOR'
  | 'COMBUSTIBLE_BAJO'
  | 'PRESION_ACEITE'
  | 'TENSION_BATERIA'
  | 'SIN_COMUNICACION'
  | 'MANTENIMIENTO'

export type AlertSeverity = 'ADVERTENCIA' | 'CRITICA'

export type AlertStatus = 'ACTIVA' | 'RESUELTA'

export type AlertCondition = 'MAYOR_QUE' | 'MENOR_QUE'

export interface Alert {
  id: string
  machineId: string
  machineCode: string
  type: AlertType
  severity: AlertSeverity
  status: AlertStatus
  condition: AlertCondition | null
  threshold: number | null
  /** El peor valor registrado: máximo o mínimo según la condición. */
  extremeValue: number | null
  /** Solo en las alertas de mantenimiento. */
  maintenancePlanId: string | null
  maintenancePlanName: string | null
  startedAt: string
  lastDetectedAt: string
  resolvedAt: string | null
  /** null si sigue activa o se resolvió sola. */
  resolvedByName: string | null
}

export interface AlertRuleUpdate {
  threshold: number | null
  minDurationSeconds: number | null
  severity: AlertSeverity
  enabled: boolean
}

export interface AlertRule extends AlertRuleUpdate {
  type: AlertType
  condition: AlertCondition | null
  source: 'INICIAL' | 'ORGANIZACION' | 'MAQUINA'
}

export type MaintenanceStatus = 'AL_DIA' | 'PROXIMO' | 'VENCIDO'

export interface MaintenancePlan {
  id: string
  machineId: string
  machineCode: string
  name: string
  intervalHours: number | null
  intervalDays: number | null
  /** Horómetro actual de la máquina. */
  currentHours: number
  status: MaintenanceStatus
  /** El criterio más avanzado, que es el que define el estado. */
  dueBy: 'HORAS' | 'DIAS'
  /** Supera 100 si está vencido. */
  progressPct: number
  elapsedHours: number | null
  /** Negativas si se pasó. */
  remainingHours: number | null
  /** Fecha sin hora, como "2026-12-30". */
  dueDate: string | null
  remainingDays: number | null
}

export type Currency = 'ARS' | 'USD'

export interface MaintenanceRecord {
  id: string
  machineId: string
  machineCode: string
  type: 'PREVENTIVO' | 'CORRECTIVO'
  description: string
  serviceDate: string
  engineHours: number
  parts: string | null
  cost: number | null
  currency: Currency | null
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
