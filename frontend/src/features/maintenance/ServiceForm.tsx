import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { apiFetch } from '@/api/client'
import type { MachineStatus, MaintenancePlan, MaintenanceRecord } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Warning } from '@/components/Warning'
import { localDate } from '@/lib/timeRange'

interface Props {
  plans: MaintenancePlan[]
  machines: MachineStatus[]
  /** Plan que se quiere cumplir al llegar desde una alerta. */
  initialPlanId: string | null
}

export function ServiceForm({ plans, machines, initialPlanId }: Props) {
  const queryClient = useQueryClient()
  const formRef = useRef<HTMLFormElement>(null)
  // Los planes vienen por urgencia: sin uno pedido, se propone el primero.
  const [initialPlan] = useState(() => plans.find(({ id }) => id === initialPlanId) ?? plans.at(0))
  const [machineId, setMachineId] = useState(initialPlan?.machineId ?? machines[0].machineId)
  const [planId, setPlanId] = useState(initialPlan?.id ?? '')
  const [savedCount, setSavedCount] = useState(0)
  const machinePlans = plans.filter((plan) => plan.machineId === machineId)
  // El plan elegido pudo darse de baja mientras tanto.
  const selectedPlanId = machinePlans.some(({ id }) => id === planId) ? planId : ''

  const save = useMutation({
    mutationFn: (body: object) =>
      apiFetch<MaintenanceRecord>('/maintenance/records', { method: 'POST', body: JSON.stringify(body) }),
    onSuccess: () => {
      setSavedCount((count) => count + 1)
      return Promise.all([
        queryClient.invalidateQueries({ queryKey: ['maintenance'] }),
        queryClient.invalidateQueries({ queryKey: ['alerts'] }),
      ])
    },
  })

  // En el celular el formulario queda debajo de las tablas.
  useEffect(() => {
    if (initialPlanId) formRef.current?.scrollIntoView({ block: 'nearest' })
  }, [initialPlanId])

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const cost = form.get('cost')
    save.mutate({
      machineId,
      planId: selectedPlanId || null,
      description: form.get('description'),
      serviceDate: form.get('serviceDate'),
      engineHours: Number(form.get('engineHours')),
      parts: form.get('parts') || null,
      cost: cost ? Number(cost) : null,
      currency: cost ? form.get('currency') : null,
    })
  }

  return (
    <form
      ref={formRef}
      aria-labelledby="service-title"
      className="flex min-w-0 flex-col gap-4 rounded-lg bg-card p-5 lg:flex-[1_1_320px]"
      onSubmit={handleSubmit}
    >
      <div className="flex flex-col gap-1">
        <h2 id="service-title" className="text-xl leading-tight font-bold">
          Registrar servicio
        </h2>
        <p className="text-muted-foreground">Al guardarlo, el plan vuelve a empezar.</p>
      </div>
      <div className="grid gap-1.5">
        <Label htmlFor="service-machine">Máquina</Label>
        <NativeSelect
          id="service-machine"
          className="w-full"
          value={machineId}
          onChange={({ target }) => {
            setMachineId(target.value)
            setPlanId(plans.find((plan) => plan.machineId === target.value)?.id ?? '')
          }}
        >
          {machines.map((machine) => (
            <NativeSelectOption key={machine.machineId} value={machine.machineId}>
              {machine.machineCode}
            </NativeSelectOption>
          ))}
        </NativeSelect>
      </div>
      <div className="grid gap-1.5">
        <Label htmlFor="service-plan">Plan</Label>
        <NativeSelect
          id="service-plan"
          className="w-full"
          value={selectedPlanId}
          onChange={({ target }) => setPlanId(target.value)}
        >
          {machinePlans.map(({ id, name }) => (
            <NativeSelectOption key={id} value={id}>
              {name}
            </NativeSelectOption>
          ))}
          <NativeSelectOption value="">Sin plan, es una reparación</NativeSelectOption>
        </NativeSelect>
      </div>
      <ServiceDetails
        // Al guardar o cambiar de máquina, el resto de los campos vuelve a empezar.
        key={`${machineId}-${savedCount}`}
        isRepair={!selectedPlanId}
        currentHours={machinePlans.at(0)?.currentHours ?? null}
      />
      {save.isError && <Warning>No se pudo guardar el servicio: {save.error.message}.</Warning>}
      {save.isSuccess && (
        <p role="status" className="font-semibold text-primary">
          Servicio guardado.
        </p>
      )}
      <Button type="submit" size="lg" disabled={save.isPending}>
        Guardar servicio
      </Button>
    </form>
  )
}

function ServiceDetails({ isRepair, currentHours }: { isRepair: boolean; currentHours: number | null }) {
  const [today] = useState(() => localDate(Date.now()))
  const [initialHours] = useState(currentHours ?? '')

  return (
    <>
      {isRepair && (
        <div className="grid gap-1.5">
          <Label htmlFor="service-description">Trabajo</Label>
          <Input id="service-description" name="description" required maxLength={200} />
        </div>
      )}
      <div className="grid grid-cols-2 gap-3">
        <div className="grid min-w-0 gap-1.5">
          <Label htmlFor="service-date">Fecha</Label>
          <Input id="service-date" name="serviceDate" type="date" required max={today} defaultValue={today} />
        </div>
        <div className="grid min-w-0 gap-1.5">
          <Label htmlFor="service-hours">Horómetro (h)</Label>
          <Input
            id="service-hours"
            name="engineHours"
            type="number"
            required
            min={0}
            step={0.1}
            defaultValue={initialHours}
          />
        </div>
      </div>
      <div className="grid gap-1.5">
        <Label htmlFor="service-parts">Repuestos</Label>
        <Input id="service-parts" name="parts" maxLength={500} placeholder="Opcional" />
      </div>
      <div className="grid grid-cols-2 gap-3">
        <div className="grid min-w-0 gap-1.5">
          <Label htmlFor="service-cost">Costo</Label>
          <Input id="service-cost" name="cost" type="number" min={0} step={0.01} placeholder="Opcional" />
        </div>
        <div className="grid min-w-0 gap-1.5">
          <Label htmlFor="service-currency">Moneda</Label>
          <NativeSelect id="service-currency" name="currency" className="w-full">
            <NativeSelectOption value="ARS">ARS</NativeSelectOption>
            <NativeSelectOption value="USD">USD</NativeSelectOption>
          </NativeSelect>
        </div>
      </div>
    </>
  )
}
