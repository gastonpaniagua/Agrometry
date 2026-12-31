import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link } from 'react-router'
import { apiFetch } from '@/api/client'
import { currentUserQuery } from '@/api/queries'
import type { Alert } from '@/api/types'
import { canServiceMachines } from '@/auth/permissions'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Warning } from '@/components/Warning'
import { formatDateTime, formatElapsed } from '@/lib/format'
import { ALERT_INFO, describeValue, SEVERITY_LABELS } from './alertInfo'

interface Props {
  label: string
  alerts: Alert[]
  updatedAt: number
}

export function AlertList({ label, alerts, updatedAt }: Props) {
  const queryClient = useQueryClient()
  const { data: user } = useQuery(currentUserQuery)
  const resolve = useMutation({
    mutationFn: (id: string) => apiFetch<Alert>(`/alerts/${encodeURIComponent(id)}/resolve`, { method: 'PATCH' }),
    // También si falla: puede que ya la haya resuelto otra persona.
    onSettled: () => queryClient.invalidateQueries({ queryKey: ['alerts'] }),
  })

  return (
    <div className="grid gap-2">
      {resolve.isError && <Warning>No se pudo resolver la alerta: {resolve.error.message}.</Warning>}
      <ul aria-label={label} className="divide-y rounded-xl bg-card ring-1 ring-foreground/10">
        {alerts.map((alert) => (
          <li key={alert.id} className="flex flex-wrap items-center gap-x-4 gap-y-2 p-3 text-sm">
            <div className="grid min-w-0 flex-1 gap-1">
              <p className="flex flex-wrap items-center gap-2">
                <Badge variant={alert.severity === 'CRITICA' ? 'destructive' : 'outline'}>
                  {SEVERITY_LABELS[alert.severity]}
                </Badge>
                <span className="font-medium">{ALERT_INFO[alert.type].label}</span>
                <Link to={`/maquinas/${alert.machineId}`} className="underline-offset-4 hover:underline">
                  {alert.machineCode}
                </Link>
              </p>
              <p className="text-xs text-muted-foreground">
                {[describeValue(alert), describeTime(alert, updatedAt)].filter(Boolean).join(' · ')}
              </p>
            </div>
            {alert.status === 'ACTIVA' && canServiceMachines(user) && (
              <Button
                variant="outline"
                size="sm"
                aria-label={`Resolver ${ALERT_INFO[alert.type].label} de ${alert.machineCode}`}
                disabled={resolve.isPending}
                onClick={() => resolve.mutate(alert.id)}
              >
                Resolver
              </Button>
            )}
          </li>
        ))}
      </ul>
    </div>
  )
}

function describeTime(alert: Alert, updatedAt: number): string {
  const start = `Desde ${formatDateTime(alert.startedAt)}`
  if (!alert.resolvedAt) {
    return `${start} (${formatElapsed(alert.startedAt, updatedAt)})`
  }
  const author = alert.resolvedByName ? `por ${alert.resolvedByName}` : 'automáticamente'
  return `${start} · Resuelta ${author} el ${formatDateTime(alert.resolvedAt)}`
}
