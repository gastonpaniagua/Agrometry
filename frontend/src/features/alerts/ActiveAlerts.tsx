import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { apiFetch } from '@/api/client'
import { currentUserQuery, fieldsQuery, fleetOverviewQuery } from '@/api/queries'
import type { Alert, MachineStatus } from '@/api/types'
import { canServiceMachines } from '@/auth/permissions'
import { ButtonLink } from '@/components/ButtonLink'
import { Button } from '@/components/ui/button'
import { Warning } from '@/components/Warning'
import { statusInfo } from '@/features/fleet/status'
import { describePlace } from '@/features/map/geometry'
import { formatElapsed, formatMoment } from '@/lib/format'
import { ALERT_INFO, alertLabel, formatAlertValue, SEVERITY_CLASSES, SEVERITY_LABELS } from './alertInfo'
import { AlertMap } from './AlertMap'

export function ActiveAlerts({ alerts, updatedAt }: { alerts: Alert[]; updatedAt: number }) {
  const queryClient = useQueryClient()
  const { data: user } = useQuery(currentUserQuery)
  const { data: overview } = useQuery(fleetOverviewQuery)
  const { data: fields = [] } = useQuery(fieldsQuery)
  const [pickedId, setPickedId] = useState<string | null>(null)
  const resolve = useMutation({
    mutationFn: (id: string) => apiFetch<Alert>(`/alerts/${encodeURIComponent(id)}/resolve`, { method: 'PATCH' }),
    // También si falla: puede que ya la haya resuelto otra persona.
    onSettled: () => queryClient.invalidateQueries({ queryKey: ['alerts'] }),
  })

  const machineOf = (alert: Alert) => overview?.machines.find(({ machineId }) => machineId === alert.machineId)
  const picked = alerts.find(({ id }) => id === pickedId)
  const shown = picked ?? alerts[0]

  return (
    <div className="flex flex-col gap-5 lg:flex-row">
      <div className="flex min-w-0 flex-col gap-3.5 lg:flex-[1_1_420px]">
        {resolve.isError && <Warning>No se pudo resolver la alerta: {resolve.error.message}.</Warning>}
        <ul aria-label="Alertas activas" className="flex flex-col gap-3.5">
          {alerts.map((alert) => {
            const machine = machineOf(alert)
            const label = alertLabel(alert)
            return (
              <li
                key={alert.id}
                className={`flex flex-col gap-3 rounded-lg bg-card px-5 py-[18px] ${alert === shown ? 'ring-3 ring-primary' : 'ring-1 ring-border'}`}
              >
                <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1.5">
                  <h2 className="text-xl leading-tight font-bold">{label}</h2>
                  <span className={`rounded px-2.5 py-0.5 text-[15px] font-semibold ${SEVERITY_CLASSES[alert.severity]}`}>
                    {SEVERITY_LABELS[alert.severity]}
                  </span>
                </div>
                <div>
                  <p className="font-semibold">
                    {alert.machineCode}
                    {machine && `, ${describePlace(machine.location, fields)}`}
                  </p>
                  <p>{describeEvidence(alert, machine)}</p>
                  <p className="text-muted-foreground">
                    Desde {formatMoment(alert.startedAt, updatedAt)}, {formatElapsed(alert.startedAt, updatedAt)}
                  </p>
                </div>
                <div className="flex flex-wrap gap-2">
                  <Button
                    variant="outline"
                    aria-pressed={alert === shown}
                    aria-label={`Ver en el mapa: ${label} de ${alert.machineCode}`}
                    onClick={() => setPickedId(alert.id)}
                  >
                    Ver en el mapa
                  </Button>
                  <ButtonLink
                    to={`/maquinas/${alert.machineId}`}
                    aria-label={`Ver máquina ${alert.machineCode}`}
                    variant="outline"
                  >
                    Ver máquina
                  </ButtonLink>
                  {canServiceMachines(user) && alert.maintenancePlanId && (
                    <ButtonLink
                      to={`/mantenimiento?plan=${alert.maintenancePlanId}`}
                      aria-label={`Registrar servicio: ${alert.maintenancePlanName} de ${alert.machineCode}`}
                    >
                      Registrar servicio
                    </ButtonLink>
                  )}
                  {canServiceMachines(user) && !alert.maintenancePlanId && (
                    <Button
                      aria-label={`Marcar resuelta: ${label} de ${alert.machineCode}`}
                      disabled={resolve.isPending}
                      onClick={() => resolve.mutate(alert.id)}
                    >
                      Marcar resuelta
                    </Button>
                  )}
                </div>
              </li>
            )
          })}
        </ul>
      </div>
      <AlertMap
        alert={shown}
        machine={machineOf(shown)}
        machineAlerts={alerts}
        fields={fields}
        scrollIntoView={picked !== undefined}
      />
    </div>
  )
}

function describeEvidence(alert: Alert, machine: MachineStatus | undefined) {
  const { type, condition, threshold, extremeValue, maintenancePlanName } = alert
  if (maintenancePlanName) {
    return `${maintenancePlanName}. Se cierra al registrar el servicio.`
  }
  if (condition && threshold !== null && extremeValue !== null) {
    const verb = condition === 'MAYOR_QUE' ? 'Llegó a' : 'Bajó a'
    return `${verb} ${formatAlertValue(type, extremeValue)}. El límite es ${formatAlertValue(type, threshold)}.`
  }
  if (type === 'SIN_COMUNICACION' && machine?.operationalStatus) {
    return `Su último estado conocido es ${statusInfo(machine.operationalStatus).label.toLowerCase()}.`
  }
  return ALERT_INFO[type].purpose
}
