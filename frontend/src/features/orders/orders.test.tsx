import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
import type { Field, FleetOverview, WorkOrder } from '@/api/types'
import App from '@/App'
import { startSession } from '@/auth/session'
import { pageOf, stubApi } from '@/test/api'
import { fieldShape } from './fieldShape'

const manager = {
  id: 'u1',
  fullName: 'Ana Ruiz',
  email: 'ana@example.com',
  role: 'FLEET_MANAGER',
  organizationId: 'o1',
  organizationName: 'Contratista Sur',
}

const field = (id: string, name: string, currentCrop: string): Field => ({
  id,
  establishmentId: 'e1',
  establishmentName: 'La Esperanza',
  name,
  currentCrop,
  notes: null,
  areaHectares: 94,
  boundary: {
    type: 'Polygon',
    coordinates: [[[-62.16, -32.73], [-62.15, -32.73], [-62.15, -32.74], [-62.16, -32.74], [-62.16, -32.73]]],
  },
})

const overview: FleetOverview = {
  totalMachines: 1,
  neverConnected: 0,
  byConnectivity: { EN_LINEA: 0, SIN_COMUNICACION: 1 },
  byOperationalStatus: { DETENIDA: 0, RALENTI: 0, TRABAJANDO: 1, EN_TRANSPORTE: 0 },
  machines: [
    {
      machineId: 'm1',
      machineCode: 'COSECHADORA-001',
      machineType: 'HARVESTER',
      operationalStatus: 'TRABAJANDO',
      operationalStatusMeasuredAt: '2026-12-30T14:05:00Z',
      connectivity: 'SIN_COMUNICACION',
      lastCommunicationAt: '2026-12-30T14:05:00Z',
      location: null,
      lastMeasurement: null,
    },
  ],
}

const harvest: WorkOrder = {
  id: 'w1',
  task: 'COSECHA',
  crop: 'Trigo',
  establishmentId: 'e1',
  establishmentName: 'La Esperanza',
  fieldId: 'f1',
  fieldName: 'Lote A',
  machineId: 'm1',
  machineCode: 'COSECHADORA-001',
  operatorId: 'p1',
  operatorName: 'María Gómez',
  plannedDate: '2026-12-30',
  notes: null,
  status: 'EN_CURSO',
  startedAt: '2026-12-30T11:00:00Z',
  finishedAt: null,
  targetHectares: 94,
  estimatedHectares: 61.1,
  progressPct: 65,
  progressUpdatedAt: '2026-12-30T14:05:00Z',
}

const transport: WorkOrder = {
  ...harvest,
  id: 'w2',
  task: 'TRANSPORTE',
  crop: 'Grano',
  fieldId: null,
  fieldName: null,
  operatorId: 'p2',
  operatorName: 'Juan Pérez',
  plannedDate: '2027-01-02',
  status: 'PENDIENTE',
  startedAt: null,
  targetHectares: null,
  estimatedHectares: null,
  progressPct: null,
  progressUpdatedAt: null,
}

const machine = (id: string, code: string, operatorId: string) => ({
  id,
  code,
  type: 'TRACTOR',
  brand: 'Marca',
  model: 'Modelo',
  manufactureYear: null,
  workingWidthM: 10,
  currentOperator: { operatorId, operatorName: operatorId },
})

const routes = (...orders: WorkOrder[]) => ({
  '/api/auth/me': { body: manager },
  '/api/fleet/overview': { body: overview },
  '/api/alerts': { body: pageOf() },
  '/api/fields': { body: pageOf(field('f1', 'Lote A', 'Trigo'), field('f2', 'Lote B', 'Soja')) },
  '/api/establishments': { body: pageOf({ id: 'e1', clientName: 'Norte', name: 'La Esperanza', locality: null }) },
  '/api/machines': { body: pageOf(machine('m1', 'COSECHADORA-001', 'p1'), machine('m2', 'TRACTOR-001', 'p2')) },
  '/api/operators': {
    body: pageOf({ id: 'p1', userId: null, fullName: 'María Gómez' }, { id: 'p2', userId: 'u2', fullName: 'Juan Pérez' }),
  },
  '/api/work-orders': { body: pageOf(...orders) },
  '/api/work-orders/w1/finish': { body: { ...harvest, status: 'TERMINADA' } },
})

const sentRequests = () => vi.mocked(fetch).mock.calls.filter(([, init]) => init?.method === 'POST')

beforeEach(() => {
  startSession('token-vigente')
  window.history.replaceState(null, '', '/ordenes')
})

test('una orden en curso muestra su avance estimado y avisa si la máquina no se comunica', async () => {
  // Arrange
  stubApi(routes(harvest))

  // Act
  render(<App />)

  // Assert
  const section = await screen.findByRole('region', { name: '1 en curso' }, { timeout: 5_000 })
  expect(within(section).getByRole('heading', { name: 'Cosecha de trigo' })).toBeVisible()
  expect(within(section).getByText('61 de 94 ha estimadas')).toBeVisible()
  expect(await within(section).findByRole('img', { name: 'Lote A: 65 % del lote hecho' })).toBeVisible()
  expect(await within(section).findByText(/^Sin comunicación desde/)).toBeVisible()
})

test('sin ancho de labor no se informan hectáreas ni avance', async () => {
  // Arrange
  stubApi(routes({ ...harvest, estimatedHectares: null, progressPct: null }))

  // Act
  render(<App />)

  // Assert
  expect(
    await screen.findByText('Sin hectáreas: falta el ancho de labor de la máquina', {}, { timeout: 5_000 }),
  ).toBeVisible()
  expect(screen.queryByText(/\d %/)).not.toBeInTheDocument()
})

test('al crear una orden se proponen el cultivo del lote y el operador de la máquina', async () => {
  // Arrange
  stubApi(routes())
  render(<App />)
  const open = await screen.findByRole('button', { name: 'Nueva orden' }, { timeout: 5_000 })
  await waitFor(() => expect(open).toBeEnabled())

  // Act
  await userEvent.click(open)
  const form = screen.getByRole('form', { name: 'Nueva orden' })
  await userEvent.selectOptions(within(form).getByLabelText('Tarea'), 'Pulverización')
  await userEvent.selectOptions(within(form).getByLabelText('Lote'), 'Lote B')
  await userEvent.selectOptions(within(form).getByLabelText('Máquina'), 'TRACTOR-001')
  await userEvent.type(within(form).getByLabelText('Empieza'), '2027-01-05')
  await userEvent.click(within(form).getByRole('button', { name: 'Guardar orden' }))

  // Assert
  await waitFor(() => expect(form).not.toBeInTheDocument())
  expect(JSON.parse(sentRequests()[0][1]?.body as string)).toEqual({
    task: 'PULVERIZACION',
    crop: 'Soja',
    establishmentId: 'e1',
    fieldId: 'f2',
    machineId: 'm2',
    operatorId: 'p2',
    plannedDate: '2027-01-05',
    notes: null,
  })
})

test('terminar una orden pide confirmación antes de enviarla', async () => {
  // Arrange
  stubApi(routes(harvest))
  render(<App />)
  const section = await screen.findByRole('region', { name: '1 en curso' }, { timeout: 5_000 })

  // Act
  await userEvent.click(await within(section).findByRole('button', { name: /^Terminar/ }))
  const sentBeforeConfirming = sentRequests().length
  await userEvent.click(within(section).getByRole('button', { name: /^Confirmar que terminó/ }))

  // Assert
  expect(sentBeforeConfirming).toBe(0)
  await waitFor(() => expect(sentRequests().map(([path]) => path)).toEqual(['/api/work-orders/w1/finish']))
})

test('un operador solo puede manejar sus órdenes y no puede crear ni cancelar', async () => {
  // Arrange
  stubApi({
    ...routes(harvest, transport),
    '/api/auth/me': { body: { ...manager, id: 'u2', role: 'OPERATOR' } },
  })

  // Act
  render(<App />)

  // Assert
  expect(
    await screen.findByRole('button', { name: 'Iniciar: Traslado de grano, La Esperanza' }, { timeout: 5_000 }),
  ).toBeVisible()
  expect(screen.queryByRole('button', { name: /^(Pausar|Terminar|Cancelar|Editar|Nueva orden)/ })).not.toBeInTheDocument()
})

test('en el celular las órdenes pendientes se muestran como fichas y no como tabla', async () => {
  // Arrange
  vi.spyOn(window, 'matchMedia').mockImplementation((query) =>
    Object.assign(new EventTarget(), {
      matches: query === '(max-width: 639px)',
      media: query,
      onchange: null,
      addListener() {},
      removeListener() {},
    }),
  )
  stubApi(routes(transport))

  // Act
  render(<App />)

  // Assert
  const list = await screen.findByRole('list', { name: 'Órdenes pendientes' }, { timeout: 5_000 })
  expect(within(list).getByText('2/1/27')).toBeVisible()
  expect(screen.queryByRole('table')).not.toBeInTheDocument()
})

test('la parte pintada del lote corresponde al avance, aunque el lote sea irregular', () => {
  // Arrange: un triángulo con el lado recto al oeste; su mitad oeste no llega a la mitad del ancho.
  const triangle = field('f3', 'Lote C', 'Soja')
  triangle.boundary.coordinates = [[[0, 0], [0, 1], [1, 0], [0, 0]]]

  // Act
  const { donePath } = fieldShape(triangle, 50)

  // Assert: se pinta hasta 1 - √0,5 del ancho.
  const xs = donePath.match(/[\d.-]+(?= )/g)?.map(Number) ?? []
  expect(Math.max(...xs)).toBeCloseTo(100 * (1 - Math.sqrt(0.5)), 0)
  expect(fieldShape(triangle, 0).donePath).toBe('')
  expect(fieldShape(triangle, 100).donePath).toBe(fieldShape(triangle, 100).path)
})
