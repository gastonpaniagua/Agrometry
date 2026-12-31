import { render, screen, within } from '@testing-library/react'
import { expect, test } from 'vitest'
import type { FleetOverview } from '@/api/types'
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
      lastMeasurement: { measuredAt: '2026-12-30T14:05:00Z', speedKmh: 8.2 },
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
  })
  startSession('token-vigente')

  // Act
  render(<App />)

  // Assert
  const list = await screen.findByRole('list', { name: 'Máquinas' }, { timeout: 5_000 })
  const machine = within(list).getByRole('button', { name: /TRACTOR-001/ })
  expect(within(machine).getByText('Último estado: Trabajando')).toBeVisible()
  expect(within(machine).getByText('Sin comunicación')).toBeVisible()
  expect(within(machine).queryByText(/km\/h/)).not.toBeInTheDocument()
  expect(screen.getByText('Trabajando, sin comunicación')).toBeInTheDocument()
})
