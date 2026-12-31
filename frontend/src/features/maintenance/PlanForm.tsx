import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { apiFetch } from '@/api/client'
import type { MachineStatus, MaintenancePlan } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Warning } from '@/components/Warning'
import { localDate } from '@/lib/timeRange'

interface Props {
  /** null para crear uno nuevo. */
  plan: MaintenancePlan | null
  machines: MachineStatus[]
  onClose: () => void
}

const numberOrNull = (value: FormDataEntryValue | null) => (value ? Number(value) : null)

export function PlanForm({ plan, machines, onClose }: Props) {
  const queryClient = useQueryClient()
  const [today] = useState(() => localDate(Date.now()))
  const [confirmingRemoval, setConfirmingRemoval] = useState(false)
  const save = useMutation({
    mutationFn: (body: object) =>
      apiFetch<MaintenancePlan>(plan ? `/maintenance/plans/${plan.id}` : '/maintenance/plans', {
        method: plan ? 'PUT' : 'POST',
        body: JSON.stringify(body),
      }),
    onSuccess: async () => {
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ['maintenance'] }),
        queryClient.invalidateQueries({ queryKey: ['alerts'] }),
      ])
      onClose()
    },
  })

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const schedule = {
      name: form.get('name'),
      intervalHours: numberOrNull(form.get('intervalHours')),
      intervalDays: numberOrNull(form.get('intervalDays')),
    }
    save.mutate(
      plan
        ? { ...schedule, active: true }
        : {
            ...schedule,
            machineId: form.get('machineId'),
            lastServiceDate: form.get('lastServiceDate') || null,
            lastServiceHours: numberOrNull(form.get('lastServiceHours')),
          },
    )
  }

  return (
    <form
      aria-label={plan ? `Editar plan de ${plan.machineCode}` : 'Nuevo plan'}
      className="flex flex-col gap-3 rounded-lg bg-background p-4"
      onSubmit={handleSubmit}
    >
      <fieldset
        disabled={save.isPending}
        className="grid min-w-0 grid-cols-[repeat(auto-fit,minmax(min(200px,100%),1fr))] items-end gap-3"
      >
        {!plan && (
          <div className="grid gap-1.5">
            <Label htmlFor="plan-machine">Máquina</Label>
            <NativeSelect id="plan-machine" name="machineId" className="w-full">
              {machines.map(({ machineId, machineCode }) => (
                <NativeSelectOption key={machineId} value={machineId}>
                  {machineCode}
                </NativeSelectOption>
              ))}
            </NativeSelect>
          </div>
        )}
        <div className="grid gap-1.5">
          <Label htmlFor="plan-name">Trabajo</Label>
          <Input id="plan-name" name="name" required maxLength={120} defaultValue={plan?.name} />
        </div>
        <div className="grid gap-1.5">
          <Label htmlFor="plan-hours">Cada (horas)</Label>
          <Input
            id="plan-hours"
            name="intervalHours"
            type="number"
            min={1}
            max={20_000}
            defaultValue={plan?.intervalHours ?? ''}
          />
        </div>
        <div className="grid gap-1.5">
          <Label htmlFor="plan-days">Cada (días)</Label>
          <Input
            id="plan-days"
            name="intervalDays"
            type="number"
            min={1}
            max={3_650}
            defaultValue={plan?.intervalDays ?? ''}
          />
        </div>
        {!plan && (
          <>
            <div className="grid gap-1.5">
              <Label htmlFor="plan-last-date">Último servicio</Label>
              <Input id="plan-last-date" name="lastServiceDate" type="date" max={today} defaultValue={today} />
            </div>
            <div className="grid gap-1.5">
              <Label htmlFor="plan-last-hours">Horómetro en ese servicio (h)</Label>
              <Input
                id="plan-last-hours"
                name="lastServiceHours"
                type="number"
                min={0}
                step={0.1}
                placeholder="El actual"
              />
            </div>
          </>
        )}
      </fieldset>
      <p className="text-[15px] text-muted-foreground">Con horas y días, vence lo que ocurra primero.</p>
      {save.isError && <Warning>No se pudo guardar el plan: {save.error.message}.</Warning>}
      <div className="flex flex-wrap gap-2">
        <Button type="submit" disabled={save.isPending}>
          Guardar plan
        </Button>
        <Button variant="outline" onClick={onClose}>
          Cancelar
        </Button>
        {plan && (
          <Button
            variant="destructive"
            className="sm:ml-auto"
            disabled={save.isPending}
            onClick={() => {
              if (!confirmingRemoval) {
                setConfirmingRemoval(true)
                return
              }
              const { name, intervalHours, intervalDays } = plan
              save.mutate({ name, intervalHours, intervalDays, active: false })
            }}
          >
            {confirmingRemoval ? 'Confirmar la baja' : 'Dar de baja'}
          </Button>
        )}
      </div>
    </form>
  )
}
