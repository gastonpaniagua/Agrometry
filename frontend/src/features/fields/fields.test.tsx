import { fireEvent, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
import type { Establishment, Field } from '@/api/types'
import App from '@/App'
import { startSession } from '@/auth/session'
import { pageOf, stubApi } from '@/test/api'

const manager = {
  id: 'u1',
  fullName: 'Ana Ruiz',
  email: 'ana@example.com',
  role: 'FLEET_MANAGER',
  organizationId: 'o1',
  organizationName: 'Contratista Sur',
}

const establishment: Establishment = {
  id: 'e1',
  clientName: 'Agropecuaria El Ceibo',
  name: 'Campo Norte',
  locality: 'Río Cuarto, Córdoba',
}

const field: Field = {
  id: 'f1',
  establishmentId: 'e1',
  establishmentName: 'Campo Norte',
  name: 'Lote 1',
  currentCrop: 'Maíz',
  notes: 'Tranquera al este',
  areaHectares: 98.3,
  boundary: {
    type: 'Polygon',
    coordinates: [
      [
        [-64.194, -33.083],
        [-64.1825, -33.0842],
        [-64.1816, -33.0755],
        [-64.194, -33.083],
      ],
    ],
  },
}

const routes = {
  '/api/auth/me': { body: manager },
  '/api/alerts': { body: pageOf() },
  '/api/fields': { body: pageOf(field) },
  '/api/fields/f1': { body: { ...field, areaHectares: 97.1 } },
  '/api/establishments': { body: pageOf(establishment) },
}

const LOADING = { timeout: 5_000 }

function sentWith(method: string) {
  const call = vi.mocked(fetch).mock.calls.find(([, init]) => init?.method === method)
  return call && JSON.parse(call[1]?.body as string)
}

beforeEach(() => {
  startSession('token-vigente')
  window.history.replaceState(null, '', '/lotes')
})

test('corregir un lote conserva las notas y el límite, y muestra la superficie recalculada', async () => {
  // Arrange
  stubApi(routes)
  render(<App />)

  // Act
  await userEvent.click(await screen.findByRole('button', { name: /Lote 1/ }, LOADING))
  const form = screen.getByRole('form', { name: 'Editar Lote 1' })
  await userEvent.clear(within(form).getByLabelText('Cultivo actual'))
  await userEvent.click(within(form).getByRole('button', { name: 'Guardar lote' }))

  // Assert
  expect(await screen.findByText('Lote 1 guardado: 97,1 ha.')).toBeVisible()
  expect(sentWith('PUT')).toEqual({
    name: 'Lote 1',
    currentCrop: null,
    notes: 'Tranquera al este',
    boundary: field.boundary,
    active: true,
  })
})

test('un lote nuevo se puede guardar recién cuando se cierra su límite en el mapa', async () => {
  // Arrange
  stubApi({ ...routes, '/api/fields': { body: pageOf() } })
  const { container } = render(<App />)
  await userEvent.click(await screen.findByRole('button', { name: 'Dibujar un lote' }, LOADING))
  const form = screen.getByRole('form', { name: 'Nuevo lote' })
  await userEvent.type(within(form).getByLabelText('Nombre'), 'Lote 7')
  const saveButton = within(form).getByRole('button', { name: 'Guardar lote' })
  expect(saveButton).toBeDisabled()
  const map = container.querySelector('.leaflet-container')!

  // Act
  for (const [clientX, clientY] of [[10, 10], [200, 10], [200, 200]]) {
    fireEvent.mouseMove(map, { clientX, clientY })
    fireEvent.click(map, { clientX, clientY })
  }
  fireEvent.click(container.querySelector('.leaflet-marker-pane .marker-icon')!, { clientX: 10, clientY: 10 })

  // Assert
  expect(saveButton).toBeEnabled()
  await userEvent.click(saveButton)
  const body = sentWith('POST')
  expect(body).toMatchObject({ name: 'Lote 7', establishmentId: 'e1', boundary: { type: 'Polygon' } })
  expect(body.boundary.coordinates[0]).toHaveLength(4)
  expect(body.boundary.coordinates[0][0]).toEqual(body.boundary.coordinates[0][3])
})

test('dar de baja un lote pide confirmación y no envía cambios sin guardar', async () => {
  // Arrange
  stubApi(routes)
  render(<App />)
  await userEvent.click(await screen.findByRole('button', { name: /Lote 1/ }, LOADING))
  await userEvent.type(screen.getByLabelText('Nombre'), ' cambiado')

  // Act
  await userEvent.click(screen.getByRole('button', { name: 'Dar de baja' }))
  expect(sentWith('PUT')).toBeUndefined()
  await userEvent.click(screen.getByRole('button', { name: 'Confirmar la baja' }))

  // Assert
  expect(await screen.findByText('Lote 1 se dio de baja.')).toBeVisible()
  expect(sentWith('PUT')).toMatchObject({ name: 'Lote 1', active: false })
})

test('un operador no puede entrar al editor', async () => {
  // Arrange
  stubApi({
    ...routes,
    '/api/auth/me': { body: { ...manager, role: 'OPERATOR' } },
    '/api/fleet/overview': { status: 503, body: { detail: 'Sin datos' } },
  })

  // Act
  render(<App />)

  // Assert
  await vi.waitFor(() => expect(window.location.pathname).toBe('/'), LOADING)
  expect(screen.queryByRole('button', { name: 'Dibujar un lote' })).not.toBeInTheDocument()
})
