import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { alertRulesQuery, currentUserQuery, fleetOverviewQuery } from '@/api/queries'
import { canManageFleet } from '@/auth/permissions'
import { BackLink } from '@/components/BackLink'
import { Page } from '@/components/Page'
import { Label } from '@/components/ui/label'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Skeleton } from '@/components/ui/skeleton'
import { Warning } from '@/components/Warning'
import { AlertRuleForm } from './AlertRuleForm'

export default function AlertRulesPage() {
  const [machineId, setMachineId] = useState('')
  const rules = useQuery(alertRulesQuery(machineId))
  const { data: overview } = useQuery(fleetOverviewQuery)
  const { data: user } = useQuery(currentUserQuery)

  return (
    <Page>
      <div className="flex flex-wrap items-end justify-between gap-x-8 gap-y-4">
        <div className="flex flex-col gap-1">
          <BackLink to="/alertas">Volver a las alertas</BackLink>
          <h1 className="text-3xl leading-tight font-bold">Reglas de alerta</h1>
          <p className="text-muted-foreground">
            Los valores iniciales son orientativos. Ajustalos según el manual de cada máquina.
          </p>
        </div>
        <div className="grid w-[280px] max-w-full gap-1.5">
          <Label htmlFor="rule-scope">Aplicar a</Label>
          <NativeSelect
            id="rule-scope"
            className="w-full"
            value={machineId}
            onChange={({ target }) => setMachineId(target.value)}
          >
            <NativeSelectOption value="">Toda la flota</NativeSelectOption>
            {overview?.machines.map((machine) => (
              <NativeSelectOption key={machine.machineId} value={machine.machineId}>
                {machine.machineCode}
              </NativeSelectOption>
            ))}
          </NativeSelect>
        </div>
      </div>
      {rules.isError && <Warning>No se pudieron cargar las reglas: {rules.error.message}.</Warning>}
      {rules.isPending && <Skeleton className="h-64" />}
      <div className="flex flex-col gap-3">
        {rules.data?.map((rule) => (
          <AlertRuleForm
            key={`${machineId}-${rule.type}`}
            rule={rule}
            machineId={machineId}
            readOnly={!canManageFleet(user)}
          />
        ))}
      </div>
    </Page>
  )
}
