import { useQuery } from '@tanstack/react-query'
import { ArrowLeft } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router'
import { alertRulesQuery, currentUserQuery, fleetOverviewQuery } from '@/api/queries'
import { canManageFleet } from '@/auth/permissions'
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
    <main className="grid content-start gap-3 p-3 lg:overflow-y-auto">
      <Link
        to="/alertas"
        className="flex w-fit items-center gap-1.5 text-sm text-muted-foreground hover:text-foreground"
      >
        <ArrowLeft className="size-4" aria-hidden="true" />
        Volver a las alertas
      </Link>
      <div className="grid gap-1">
        <h1 className="text-xl font-semibold">Reglas de alerta</h1>
        <p className="text-sm text-muted-foreground">
          Los valores iniciales son orientativos. Ajustalos según el manual de cada máquina.
        </p>
      </div>
      <div className="grid w-fit gap-1.5">
        <Label htmlFor="rule-scope">Aplicar a</Label>
        <NativeSelect id="rule-scope" value={machineId} onChange={({ target }) => setMachineId(target.value)}>
          <NativeSelectOption value="">Toda la flota</NativeSelectOption>
          {overview?.machines.map((machine) => (
            <NativeSelectOption key={machine.machineId} value={machine.machineId}>
              {machine.machineCode}
            </NativeSelectOption>
          ))}
        </NativeSelect>
      </div>
      {rules.isError && <Warning>No se pudieron cargar las reglas: {rules.error.message}.</Warning>}
      {rules.isPending && <Skeleton className="h-64" />}
      {rules.data?.map((rule) => (
        <AlertRuleForm
          key={`${machineId}-${rule.type}`}
          rule={rule}
          machineId={machineId}
          readOnly={!canManageFleet(user)}
        />
      ))}
    </main>
  )
}
