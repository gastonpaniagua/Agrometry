import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
import type { Alert, FleetOverview, MachineStatus, MaintenancePlan, MaintenanceRecord } from '@/api/types'
import App from '@/App'
import { startSession } from '@/auth/session'
import { pageOf, stubApi } from '@/test/api'

const technician = {
  id: 'u1',
  fullName: 'Ana Ruiz',
  email: 'ana@example.com',
  role: 'TECHNICIAN',
  organizationId: 'o1',
  organizationName: 'Contratista Sur',
}

const machine = (machineId: string, machineCode: string): MachineStatus => ({
  machineId,
  machineCode,
  machineType: 'TRACTOR',
  operationalStatus: null,
  operationalStatusMeasuredAt: null,
  connectivity: null,
  lastCommunicationAt: null,
  location: null,
  lastMeasurement: null,
})

const overview: FleetOverview = {
  totalMachines: 2,
  neverConnected: 2,
  byConnectivity: { EN_LINEA: 0, SIN_COMUNICACION: 0 },
  byOperationalStatus: { DETENIDA: 0, RALENTI: 0, TRABAJANDO: 0, EN_TRANSPORTE: 0 },
  machines: [machine('m2', 'PULVERIZADORA-001'), machine('m1', 'TRACTOR-001')],
}

const overdue: MaintenancePlan = {
  id: 'p1',
  machineId: 'm1',
  machineCode: 'TRACTOR-001',
  name: 'Aceite de motor',
  intervalHours: 250,
  intervalDays: 365,
  currentHours: 2478,
  status: 'VENCIDO',
  dueBy: 'HORAS',
  progressPct: 105.2,
  elapsedHours: 263,
  remainingHours: -13,
  dueDate: '2027-06-01',
  remainingDays: 152,
}

const upcoming: MaintenancePlan = {
  ...overdue,
  id: 'p2',
  machineId: 'm2',
  machineCode: 'PULVERIZADORA-001',
  name: 'Filtros y picos',
  intervalHours: null,
  intervalDays: 180,
  status: 'PROXIMO',
  dueBy: 'DIAS',
  progressPct: 90.5,
  elapsedHours: null,
  remainingHours: null,
  dueDate: '2027-01-01',
  remainingDays: 17,
}

const pumpChange: MaintenanceRecord = {
  id: 'r1',
  machineId: 'm2',
  machineCode: 'PULVERIZADORA-001',
  type: 'CORRECTIVO',
  description: 'Cambio de bomba',
  serviceDate: '2026-12-04',
  engineHours: 3098,
  parts: null,
  cost: 1150,
  currency: 'USD',
}

const maintenanceAlert: Alert = {
  id: 'a1',
  machineId: 'm1',
  machineCode: 'TRACTOR-001',
  type: 'MANTENIMIENTO',
  severity: 'CRITICA',
  status: 'ACTIVA',
  condition: null,
  threshold: null,
  extremeValue: null,
  maintenancePlanId: 'p1',
  maintenancePlanName: 'Aceite de motor',
  startedAt: '2026-12-30T14:05:00Z',
  lastDetectedAt: '2026-12-30T14:08:00Z',
  resolvedAt: null,
  resolvedByName: null,
}

const routes = {
  '/api/auth/me': { body: technician },
  '/api/fleet/overview': { body: overview },
  '/api/fields': { body: pageOf() },
  '/api/alerts': { body: pageOf(maintenanceAlert) },
  '/api/maintenance/plans': { body: [overdue, upcoming] },
  '/api/maintenance/records': { body: pageOf(pumpChange) },
}

beforeEach(() => startSession('token-vigente'))

test('la página muestra cuánto falta o se pasó cada servicio, y las fechas sin correrse un día', async () => {
  // Arrange
  stubApi(routes)
  window.history.replaceState(null, '', '/mantenimiento')

  // Act
  render(<App />)

  // Assert
  expect(await screen.findByRole('heading', { name: '1 servicio vencido y 1 próximo' }, { timeout: 5_000 })).toBeVisible()
  expect(screen.getByText('Aceite de motor, cada 250 h o 365 días')).toBeVisible()
  expect(screen.getByText('263 h, se pasó por 13 h')).toBeVisible()
  expect(screen.getByText('Vence el 1/1/27, faltan 17 días')).toBeVisible()
  const services = await screen.findByRole('region', { name: 'Tabla de servicios realizados' })
  expect(within(services).getByText('4/12/26')).toBeVisible()
  expect(within(services).getByText('USD 1.150')).toBeVisible()
})

test('desde la alerta de mantenimiento se registra el servicio de ese plan', async () => {
  // Arrange
  stubApi(routes)
  window.history.replaceState(null, '', '/alertas')
  render(<App />)
  const list = await screen.findByRole('list', { name: 'Alertas activas' }, { timeout: 5_000 })
  expect(within(list).getByRole('heading', { name: 'Servicio vencido' })).toBeVisible()
  const link = await within(list).findByRole('link', { name: 'Registrar servicio: Aceite de motor de TRACTOR-001' })
  expect(within(list).queryByRole('button', { name: /Marcar resuelta/ })).not.toBeInTheDocument()

  // Act
  await userEvent.click(link)
  const form = await screen.findByRole('form', { name: 'Registrar servicio' }, { timeout: 5_000 })
  await userEvent.type(within(form).getByLabelText('Costo'), '385000')
  await userEvent.click(within(form).getByRole('button', { name: 'Guardar servicio' }))

  // Assert
  expect(await within(form).findByText('Servicio guardado.')).toBeVisible()
  const post = vi.mocked(fetch).mock.calls.find(([, init]) => init?.method === 'POST')
  expect(JSON.parse(post?.[1]?.body as string)).toMatchObject({
    machineId: 'm1',
    planId: 'p1',
    engineHours: 2478,
    cost: 385000,
    currency: 'ARS',
  })
})

test('un operador ve el mantenimiento, pero no puede modificarlo', async () => {
  // Arrange
  stubApi({ ...routes, '/api/auth/me': { body: { ...technician, role: 'OPERATOR' } } })
  window.history.replaceState(null, '', '/mantenimiento')

  // Act
  render(<App />)

  // Assert
  expect(await screen.findByText('263 h, se pasó por 13 h', {}, { timeout: 5_000 })).toBeVisible()
  expect(await screen.findByText(technician.fullName)).toBeInTheDocument()
  expect(screen.queryByRole('form', { name: 'Registrar servicio' })).not.toBeInTheDocument()
  expect(screen.queryByRole('button', { name: /Nuevo plan|Editar/ })).not.toBeInTheDocument()
})
