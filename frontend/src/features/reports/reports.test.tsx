import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, test, vi } from 'vitest'
import type { EngineUsage, MachineUsage, UsageReport } from '@/api/types'
import App from '@/App'
import { startSession } from '@/auth/session'
import { pageOf, stubApi } from '@/test/api'
import { usageCsv } from './usageCsv'

const user = {
  id: 'u1',
  fullName: 'Ana Ruiz',
  email: 'ana@example.com',
  role: 'FLEET_MANAGER',
  organizationId: 'o1',
  organizationName: 'Contratista Sur',
}

const harvesterUsage: EngineUsage = {
  engineHours: 54,
  workingHours: 46,
  transportHours: 3,
  idleHours: 5,
  fuelLiters: 1840,
  fuelCoverage: 'COMPLETA',
}

const harvester: MachineUsage = {
  machineId: 'm1',
  machineCode: 'COSECHADORA-001',
  machineType: 'HARVESTER',
  usage: harvesterUsage,
  estimatedHectares: 276,
  missingWorkingWidth: false,
  estimatedLitersPerHectare: 6.7,
}

const tractor: MachineUsage = {
  machineId: 'm2',
  machineCode: 'TRACTOR-002',
  machineType: 'TRACTOR',
  usage: { engineHours: 20, workingHours: 15, transportHours: 3, idleHours: 2, fuelLiters: null, fuelCoverage: 'SIN_DATOS' },
  estimatedHectares: null,
  missingWorkingWidth: true,
  estimatedLitersPerHectare: null,
}

const report: UsageReport = {
  from: '2026-12-08',
  to: '2026-12-14',
  totals: {
    engineHours: 74,
    workingHours: 61,
    transportHours: 6,
    idleHours: 7,
    fuelLiters: 1840,
    fuelCoverage: 'PARCIAL',
  },
  machines: [harvester, tractor],
}

const idleFleet: EngineUsage = {
  engineHours: 0,
  workingHours: 0,
  transportHours: 0,
  idleHours: 0,
  fuelLiters: null,
  fuelCoverage: 'SIN_DATOS',
}

const stubReport = (body: unknown, status = 200) =>
  stubApi({
    '/api/auth/me': { body: user },
    '/api/alerts': { body: pageOf() },
    '/api/analytics/usage': { status, body },
  })

const requestedPeriods = () =>
  vi
    .mocked(fetch)
    .mock.calls.map(([path]) => String(path))
    .filter((path) => path.startsWith('/api/analytics/usage'))
    .map((path) => path.split('?')[1])

beforeEach(() => {
  startSession('token-vigente')
  window.history.replaceState(null, '', '/reportes?desde=2026-12-08&hasta=2026-12-14')
})

test('muestra el resumen, las barras y la tabla con los datos recibidos', async () => {
  // Arrange
  stubReport(report)

  // Act
  render(<App />)

  // Assert
  const summary = await screen.findByRole('region', { name: 'Resumen' }, { timeout: 5_000 })
  expect(screen.getByText('Del martes 8 al lunes 14 de diciembre de 2026')).toBeVisible()
  expect(within(summary).getByText('61 h')).toBeVisible()
  expect(within(summary).getByText('82 % del tiempo con motor encendido')).toBeVisible()
  expect(within(summary).getByText('1.840 L')).toBeVisible()
  expect(screen.getByRole('img', { name: '46 h trabajando, 3 h en transporte, 5 h en ralentí' })).toBeVisible()
  expect(screen.getByRole('columnheader', { name: 'Consumo por ha estimado' })).toBeVisible()
  expect(screen.getByText(/solo cuenta lo hecho en órdenes de trabajo/)).toBeVisible()
  const row = screen.getByRole('row', { name: /^COSECHADORA-001/ })
  expect(within(row).getAllByRole('cell').map(({ textContent }) => textContent)).toEqual([
    '54 h',
    '9 %',
    '1.840 L',
    '276 ha',
    '6,7 L/ha',
  ])
})

test('cambiar el período actualiza la consulta y la URL', async () => {
  // Arrange
  stubReport(report)
  render(<App />)
  await screen.findByRole('region', { name: 'Resumen' }, { timeout: 5_000 })

  // Act: un período de 32 días no se consulta; uno de 31, sí.
  await userEvent.click(screen.getByRole('button', { name: 'Elegir fechas' }))
  const from = screen.getByLabelText('Desde')
  await userEvent.clear(from)
  await userEvent.type(from, '2026-11-13')
  await userEvent.click(screen.getByRole('button', { name: 'Ver período' }))
  const error = screen.getByRole('alert').textContent
  const requestsWithError = requestedPeriods()
  await userEvent.clear(from)
  await userEvent.type(from, '2026-11-14')
  await userEvent.click(screen.getByRole('button', { name: 'Ver período' }))

  // Assert
  expect(error).toBe('El período no puede superar los 31 días.')
  expect(requestsWithError).toEqual(['from=2026-12-08&to=2026-12-14'])
  await waitFor(() => expect(requestedPeriods().at(-1)).toBe('from=2026-11-14&to=2026-12-14'))
  expect(window.location.search).toBe('?desde=2026-11-14&hasta=2026-12-14')

  // Act
  await userEvent.click(screen.getByRole('button', { name: 'Últimos 30 días' }))

  // Assert
  await waitFor(() => expect(requestedPeriods()).toHaveLength(3))
  const last = new URLSearchParams(requestedPeriods().at(-1))
  expect(Date.parse(last.get('to') ?? '') - Date.parse(last.get('from') ?? '')).toBe(29 * 86_400_000)
  expect(window.location.search).toBe('?periodo=30d')
  expect(screen.getByRole('button', { name: 'Últimos 30 días' })).toHaveAttribute('aria-pressed', 'true')
})

test('sin ancho de labor o sin sensor de consumo se muestra el motivo y nunca un cero', async () => {
  // Arrange
  const withoutSensor = { ...harvester, usage: tractor.usage, estimatedLitersPerHectare: null }
  stubReport({ ...report, totals: tractor.usage, machines: [withoutSensor, tractor] })

  // Act
  render(<App />)

  // Assert
  const row = await screen.findByRole('row', { name: /^TRACTOR-002/ }, { timeout: 5_000 })
  expect(within(row).getByText('Sin medición de consumo')).toBeVisible()
  expect(within(row).getAllByText('Falta el ancho de labor')).toHaveLength(2)
  expect(within(row).queryByRole('link')).not.toBeInTheDocument()
  expect(within(screen.getByRole('row', { name: /^COSECHADORA-001/ })).getAllByText('Sin medición de consumo')).toHaveLength(2)
  expect(screen.getByText('Ninguna máquina informó su consumo')).toBeVisible()
  expect(screen.queryByText(/^0 (L|ha|L\/ha)$/)).not.toBeInTheDocument()
})

test('en el celular la tabla se muestra como fichas', async () => {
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
  stubReport(report)

  // Act
  render(<App />)

  // Assert
  const list = await screen.findByRole('list', { name: 'Consumo y superficie' }, { timeout: 5_000 })
  expect(within(list).getAllByRole('listitem')).toHaveLength(2)
  expect(within(list).getByText('6,7 L/ha')).toBeVisible()
  expect(screen.queryByRole('table')).not.toBeInTheDocument()
})

test('un período sin datos y un error muestran mensajes distintos', async () => {
  // Arrange
  stubReport({ ...report, totals: idleFleet, machines: [{ ...harvester, usage: idleFleet }] })

  // Act
  const { unmount } = render(<App />)

  // Assert
  expect(await screen.findByText(/^No hay actividad registrada en este período/, {}, { timeout: 5_000 })).toBeVisible()
  expect(screen.queryByText(/No se pudo cargar/)).not.toBeInTheDocument()
  expect(screen.queryByRole('table')).not.toBeInTheDocument()

  // Arrange
  unmount()
  stubReport({ detail: 'El período no es válido' }, 400)

  // Act
  render(<App />)

  // Assert
  expect(await screen.findByText('No se pudo cargar el reporte: El período no es válido.', {}, { timeout: 5_000 })).toBeVisible()
  expect(screen.queryByText(/No hay actividad/)).not.toBeInTheDocument()
})

test('exportar descarga los datos en pantalla sin volver a consultar', async () => {
  // Arrange
  stubReport(report)
  const createObjectURL = vi.fn<(file: Blob) => string>(() => 'blob:reporte')
  const revokeObjectURL = vi.fn()
  vi.stubGlobal('URL', Object.assign(class extends URL {}, { createObjectURL, revokeObjectURL }))
  const downloads: string[] = []
  vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
    downloads.push(`${this.download} ${this.href}`)
  })
  render(<App />)

  // Act
  await userEvent.click(await screen.findByRole('button', { name: 'Exportar CSV' }, { timeout: 5_000 }))

  // Assert: el BOM se busca en los bytes, porque al leer el texto se descarta.
  expect(downloads).toEqual(['uso-flota_2026-12-08_2026-12-14.csv blob:reporte'])
  const bytes = new Uint8Array(await createObjectURL.mock.calls[0][0].arrayBuffer())
  expect([...bytes.slice(0, 3)]).toEqual([0xef, 0xbb, 0xbf])
  expect(new TextDecoder().decode(bytes)).toBe(usageCsv(report))
  expect(revokeObjectURL).toHaveBeenCalledWith('blob:reporte')
  expect(requestedPeriods()).toHaveLength(1)
})

test('no se puede exportar durante la carga, con un error ni sin actividad', async () => {
  // Arrange
  const exportButton = () => screen.queryByRole('button', { name: 'Exportar CSV' })
  stubReport({ ...report, totals: idleFleet, machines: [{ ...harvester, usage: idleFleet }] })
  const respond = vi.mocked(fetch).getMockImplementation()!
  let finishLoading = () => {}
  const loading = new Promise<void>((resolve) => (finishLoading = resolve))
  vi.mocked(fetch).mockImplementation(async (input, init) => {
    if (String(input).startsWith('/api/analytics/usage')) await loading
    return respond(input, init)
  })

  // Act
  const { unmount } = render(<App />)

  // Assert
  expect(await screen.findByRole('heading', { name: 'Uso de la flota' }, { timeout: 5_000 })).toBeVisible()
  expect(screen.queryByText(/No hay actividad/)).not.toBeInTheDocument()
  expect(exportButton()).not.toBeInTheDocument()

  // Act
  finishLoading()

  // Assert
  expect(await screen.findByText(/No hay actividad/)).toBeVisible()
  expect(exportButton()).not.toBeInTheDocument()

  // Arrange
  unmount()
  stubReport({ detail: 'El período no es válido' }, 400)

  // Act
  render(<App />)

  // Assert
  expect(await screen.findByText(/No se pudo cargar el reporte/, {}, { timeout: 5_000 })).toBeVisible()
  expect(exportButton()).not.toBeInTheDocument()
})
