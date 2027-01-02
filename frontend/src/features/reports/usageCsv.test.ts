import { expect, test } from 'vitest'
import type { MachineUsage, UsageReport } from '@/api/types'
import { usageCsv } from './usageCsv'

const harvester: MachineUsage = {
  machineId: 'm1',
  machineCode: 'COSECHADORA-001',
  machineType: 'HARVESTER',
  usage: {
    engineHours: 54.25,
    workingHours: 46,
    transportHours: 3.05,
    idleHours: 5.2,
    fuelLiters: 1840.5,
    fuelCoverage: 'COMPLETA',
  },
  estimatedHectares: 276.1,
  missingWorkingWidth: false,
  estimatedLitersPerHectare: 6.67,
}

const reportOf = (...machines: MachineUsage[]): UsageReport => ({
  from: '2026-12-08',
  to: '2026-12-14',
  totals: harvester.usage,
  machines,
})

/** Sirve mientras ninguna celda tenga separadores ni saltos de línea. */
const rowsOf = (csv: string) =>
  csv
    .trimEnd()
    .split('\r\n')
    .map((row) => row.split(';'))

test('un reporte completo genera los encabezados y una fila por máquina, sin total', () => {
  // Arrange
  const parked: MachineUsage = {
    ...harvester,
    machineCode: 'CAMION-001',
    machineType: 'TRUCK',
    usage: {
      engineHours: 0,
      workingHours: 0,
      transportHours: 0,
      idleHours: 0,
      fuelLiters: null,
      fuelCoverage: 'SIN_DATOS',
    },
    estimatedHectares: null,
    estimatedLitersPerHectare: null,
  }

  // Act
  const csv = usageCsv(reportOf(harvester, parked))

  // Assert
  expect(csv).toBe(
    'Desde;Hasta;Máquina;Tipo;Motor encendido (h);Trabajando (h);En transporte (h);En ralentí (h);' +
      'Combustible (L);Superficie estimada (ha);Consumo estimado (L/ha);Observaciones\r\n' +
      '2026-12-08;2026-12-14;COSECHADORA-001;Cosechadora;54,25;46;3,05;5,2;1840,5;276,1;6,67;\r\n' +
      '2026-12-08;2026-12-14;CAMION-001;Camión;0;0;0;0;;;;Sin actividad\r\n',
  )
})

test('sin ancho de labor o sin sensor de consumo la celda queda vacía y se informa el motivo', () => {
  // Arrange
  const withoutWidth: MachineUsage = {
    ...harvester,
    estimatedHectares: null,
    missingWorkingWidth: true,
    estimatedLitersPerHectare: null,
  }
  const withoutSensor: MachineUsage = {
    ...harvester,
    usage: { ...harvester.usage, fuelLiters: null, fuelCoverage: 'SIN_DATOS' },
    estimatedLitersPerHectare: null,
  }

  // Act
  const [, widthRow, sensorRow] = rowsOf(usageCsv(reportOf(withoutWidth, withoutSensor)))

  // Assert
  expect(widthRow.slice(8)).toEqual(['1840,5', '', '', 'Falta el ancho de labor'])
  expect(sensorRow.slice(8)).toEqual(['', '276,1', '', 'Sin medición de consumo'])
})

test('con medición parcial se informan los litros medidos y se aclara que falta una parte', () => {
  // Arrange
  const partial: MachineUsage = {
    ...harvester,
    usage: { ...harvester.usage, fuelLiters: 900, fuelCoverage: 'PARCIAL' },
    estimatedLitersPerHectare: null,
  }

  // Act
  const [, row] = rowsOf(usageCsv(reportOf(partial)))

  // Assert
  expect(row.slice(8)).toEqual(['900', '276,1', '', 'Medición de consumo incompleta'])
})

test('un código con separadores, comillas o saltos de línea no rompe las columnas', () => {
  // Arrange
  const machine = { ...harvester, machineCode: 'Tolva; "la vieja"\nazul' }

  // Act
  const csv = usageCsv(reportOf(machine))

  // Assert
  expect(csv).toContain('2026-12-14;"Tolva; ""la vieja""\nazul";Cosechadora;54,25;')
})

test.each(['=1+1', '+54', '-2', '@SUM(A1)', ' =1+1'])('un código que empieza como fórmula se exporta como texto: %s', (code) => {
  // Act
  const [, row] = rowsOf(usageCsv(reportOf({ ...harvester, machineCode: code })))

  // Assert
  expect(row[2]).toBe(`'${code}`)
})
