import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'
import type { Alert, FleetOverview } from '@/api/types'
import { getToken, startSession } from '@/auth/session'
import { pageOf, stubApi } from '@/test/api'
import App from './App'

const user = {
  id: 'u1',
  fullName: 'Ana Ruiz',
  email: 'ana@example.com',
  role: 'ADMIN',
  organizationId: 'o1',
  organizationName: 'Contratista Sur',
}

const offlineMachine: FleetOverview = {
  totalMachines: 1,
  neverConnected: 0,
  byConnectivity: { EN_LINEA: 0, SIN_COMUNICACION: 1 },
  byOperationalStatus: { DETENIDA: 0, RALENTI: 0, TRABAJANDO: 1, EN_TRANSPORTE: 0 },
  machines: [
    {
      machineId: 'm1',
      machineCode: 'TRACTOR-001',
      machineType: 'TRACTOR',
      operationalStatus: 'TRABAJANDO',
      operationalStatusMeasuredAt: '2026-12-30T14:05:00Z',
      connectivity: 'SIN_COMUNICACION',
      lastCommunicationAt: '2026-12-30T14:05:00Z',
      location: { latitude: -33.0441, longitude: -64.3862, measuredAt: '2026-12-30T14:05:00Z' },
      lastMeasurement: {
        measuredAt: '2026-12-30T14:05:00Z',
        speedKmh: 8.2,
        engineTemperatureC: 88,
        fuelLevelPct: 58,
        engineHours: 2478,
      },
    },
  ],
}

test('un 401 cierra la sesión y lleva al login', async () => {
  // Arrange
  const unauthorized = { status: 401, body: { detail: 'Se requiere un token válido' } }
  stubApi({
    '/api/auth/me': unauthorized,
    '/api/fleet/overview': unauthorized,
    '/api/fields': unauthorized,
    '/api/establishments': unauthorized,
    '/api/alerts': unauthorized,
  })
  startSession('token-vencido')

  // Act
  render(<App />)

  // Assert
  expect(await screen.findByText('Tu sesión venció. Volvé a ingresar.')).toBeVisible()
  expect(window.location.pathname).toBe('/login')
  expect(getToken()).toBeNull()
  expect(sessionStorage).toHaveLength(0)
})

test('una máquina sin comunicación conserva visible su último estado operativo', async () => {
  // Arrange
  stubApi({
    '/api/auth/me': { body: user },
    '/api/fleet/overview': { body: offlineMachine },
    '/api/fields': { body: pageOf() },
    '/api/establishments': { body: pageOf() },
    '/api/alerts': { body: pageOf() },
  })
  startSession('token-vigente')

  // Act
  render(<App />)

  // Assert
  const list = await screen.findByRole('list', { name: 'Máquinas' }, { timeout: 5_000 })
  const machine = within(list).getByRole('button', { name: /TRACTOR-001/ })
  expect(within(machine).getByText('Último estado: trabajando')).toBeVisible()
  expect(within(machine).getByText(/^Sin comunicación/)).toBeVisible()
  expect(within(machine).queryByText(/km\/h/)).not.toBeInTheDocument()
  expect(screen.getByText('Trabajando, sin comunicación')).toBeInTheDocument()
})

const overheating: Alert = {
  id: 'a1',
  machineId: 'm1',
  machineCode: 'TRACTOR-001',
  type: 'TEMPERATURA_MOTOR',
  severity: 'CRITICA',
  status: 'ACTIVA',
  condition: 'MAYOR_QUE',
  threshold: 105,
  extremeValue: 112.4,
  maintenancePlanId: null,
  maintenancePlanName: null,
  startedAt: '2026-12-30T14:05:00Z',
  lastDetectedAt: '2026-12-30T14:08:00Z',
  resolvedAt: null,
  resolvedByName: null,
}

test('un técnico ve la alerta con su valor y límite, y puede resolverla', async () => {
  // Arrange
  stubApi({
    '/api/auth/me': { body: { ...user, role: 'TECHNICIAN' } },
    '/api/fleet/overview': { body: offlineMachine },
    '/api/fields': { body: pageOf() },
    '/api/alerts': { body: pageOf(overheating) },
    '/api/alerts/a1/resolve': { body: { ...overheating, status: 'RESUELTA' } },
  })
  startSession('token-vigente')
  window.history.replaceState(null, '', '/alertas')
  render(<App />)
  const list = await screen.findByRole('list', { name: 'Alertas activas' }, { timeout: 5_000 })
  expect(within(list).getByText('Llegó a 112,4 °C. El límite es 105 °C.')).toBeVisible()

  // Act
  await userEvent.click(await within(list).findByRole('button', { name: /Marcar resuelta: Temperatura de motor alta/ }))

  // Assert
  expect(fetch).toHaveBeenCalledWith('/api/alerts/a1/resolve', expect.objectContaining({ method: 'PATCH' }))
})

test('un operador ve las alertas, pero no puede resolverlas', async () => {
  // Arrange
  stubApi({
    '/api/auth/me': { body: { ...user, role: 'OPERATOR' } },
    '/api/fleet/overview': { body: offlineMachine },
    '/api/fields': { body: pageOf() },
    '/api/alerts': { body: pageOf(overheating) },
  })
  startSession('token-vigente')
  window.history.replaceState(null, '', '/alertas')

  // Act
  render(<App />)

  // Assert
  expect(await screen.findByRole('list', { name: 'Alertas activas' }, { timeout: 5_000 })).toBeVisible()
  expect(await screen.findByText(user.fullName)).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: /Marcar resuelta/ })).not.toBeInTheDocument()
})

test('el marcador del mapa indica la severidad de la alerta', async () => {
  // Arrange
  stubApi({
    '/api/auth/me': { body: user },
    '/api/fleet/overview': { body: offlineMachine },
    '/api/fields': { body: pageOf() },
    '/api/establishments': { body: pageOf() },
    '/api/alerts': { body: pageOf(overheating) },
  })
  startSession('token-vigente')

  // Act
  render(<App />)

  // Assert
  expect(
    await screen.findByText('Trabajando, sin comunicación, alerta crítica', {}, { timeout: 5_000 }),
  ).toBeInTheDocument()
})
