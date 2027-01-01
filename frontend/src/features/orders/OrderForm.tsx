import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { apiFetch } from '@/api/client'
import type { Establishment, Field, Machine, Operator, WorkOrder, WorkTask } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Warning } from '@/components/Warning'
import { WORK_TASKS } from './orderInfo'

interface Props {
  /** null para crear una nueva. */
  order: WorkOrder | null
  establishments: Establishment[]
  fields: Field[]
  machines: Machine[]
  operators: Operator[]
  onClose: () => void
}

const TASKS = Object.entries(WORK_TASKS) as [WorkTask, string][]

export function OrderForm({ order, establishments, fields, machines, operators, onClose }: Props) {
  const queryClient = useQueryClient()
  const formRef = useRef<HTMLFormElement>(null)
  const fieldsOf = (id: string) => fields.filter((field) => field.establishmentId === id)
  const operatorOf = (id: string) => machines.find((machine) => machine.id === id)?.currentOperator?.operatorId
  const cropOf = (id: string) => fields.find((field) => field.id === id)?.currentCrop ?? ''

  const [task, setTask] = useState<WorkTask>(order?.task ?? 'SIEMBRA')
  const [establishmentId, setEstablishmentId] = useState(order?.establishmentId ?? establishments[0].id)
  const [fieldId, setFieldId] = useState(order ? (order.fieldId ?? '') : (fieldsOf(establishmentId)[0]?.id ?? ''))
  const [crop, setCrop] = useState(order ? (order.crop ?? '') : cropOf(fieldId))
  const [machineId, setMachineId] = useState(order?.machineId ?? machines[0].id)
  const [operatorId, setOperatorId] = useState(order?.operatorId ?? operatorOf(machineId) ?? operators[0].id)
  const isTransport = task === 'TRANSPORTE'
  const availableFields = fieldsOf(establishmentId)

  useEffect(() => {
    formRef.current?.scrollIntoView({ block: 'nearest' })
    formRef.current?.querySelector('select')?.focus({ preventScroll: true })
  }, [])

  const save = useMutation({
    mutationFn: (body: object) =>
      apiFetch<WorkOrder>(order ? `/work-orders/${order.id}` : '/work-orders', {
        method: order ? 'PUT' : 'POST',
        body: JSON.stringify(body),
      }),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['work-orders'] })
      onClose()
    },
  })

  function chooseField(id: string) {
    // Lo que se haya escrito a mano se respeta; lo propuesto por el lote anterior, no.
    if (crop === cropOf(fieldId)) setCrop(cropOf(id))
    setFieldId(id)
  }

  function chooseTask(next: WorkTask) {
    setTask(next)
    if (next !== 'TRANSPORTE' && !fieldId) chooseField(availableFields[0]?.id ?? '')
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    save.mutate({
      task,
      crop: crop.trim() || null,
      establishmentId,
      fieldId: fieldId || null,
      machineId,
      operatorId,
      plannedDate: form.get('plannedDate') || null,
      notes: form.get('notes') || null,
    })
  }

  return (
    <form
      ref={formRef}
      aria-labelledby="order-form-title"
      className="flex flex-col gap-4 rounded-lg bg-card p-5"
      onSubmit={handleSubmit}
    >
      <h2 id="order-form-title" className="text-xl leading-tight font-bold">
        {order ? 'Editar orden' : 'Nueva orden'}
      </h2>
      <fieldset
        disabled={save.isPending}
        className="grid min-w-0 grid-cols-[repeat(auto-fit,minmax(min(220px,100%),1fr))] items-start gap-3"
      >
        <div className="grid min-w-0 gap-1.5">
          <Label htmlFor="order-task">Tarea</Label>
          <NativeSelect
            id="order-task"
            className="w-full"
            value={task}
            onChange={({ target }) => chooseTask(target.value as WorkTask)}
          >
            {TASKS.map(([value, label]) => (
              <NativeSelectOption key={value} value={value}>
                {label}
              </NativeSelectOption>
            ))}
          </NativeSelect>
        </div>
        <div className="grid min-w-0 gap-1.5">
          <Label htmlFor="order-establishment">Establecimiento</Label>
          <NativeSelect
            id="order-establishment"
            className="w-full"
            value={establishmentId}
            onChange={({ target }) => {
              setEstablishmentId(target.value)
              chooseField(fieldsOf(target.value)[0]?.id ?? '')
            }}
          >
            {establishments.map(({ id, name }) => (
              <NativeSelectOption key={id} value={id}>
                {name}
              </NativeSelectOption>
            ))}
          </NativeSelect>
        </div>
        <div className="grid min-w-0 gap-1.5">
          <Label htmlFor="order-field">Lote</Label>
          <NativeSelect
            id="order-field"
            className="w-full"
            required={!isTransport}
            value={fieldId}
            onChange={({ target }) => chooseField(target.value)}
          >
            {(isTransport || availableFields.length === 0) && (
              <NativeSelectOption value="">{isTransport ? 'Sin lote' : 'No hay lotes'}</NativeSelectOption>
            )}
            {availableFields.map(({ id, name }) => (
              <NativeSelectOption key={id} value={id}>
                {name}
              </NativeSelectOption>
            ))}
          </NativeSelect>
        </div>
        <div className="grid min-w-0 gap-1.5">
          <Label htmlFor="order-crop">{isTransport ? 'Carga' : 'Cultivo'}</Label>
          <Input
            id="order-crop"
            maxLength={60}
            placeholder="Opcional"
            value={crop}
            onChange={({ target }) => setCrop(target.value)}
          />
        </div>
        <div className="grid min-w-0 gap-1.5">
          <Label htmlFor="order-machine">Máquina</Label>
          <NativeSelect
            id="order-machine"
            className="w-full"
            value={machineId}
            onChange={({ target }) => {
              setMachineId(target.value)
              setOperatorId(operatorOf(target.value) ?? operatorId)
            }}
          >
            {machines.map(({ id, code }) => (
              <NativeSelectOption key={id} value={id}>
                {code}
              </NativeSelectOption>
            ))}
          </NativeSelect>
        </div>
        <div className="grid min-w-0 gap-1.5">
          <Label htmlFor="order-operator">Operador</Label>
          <NativeSelect
            id="order-operator"
            className="w-full"
            value={operatorId}
            onChange={({ target }) => setOperatorId(target.value)}
          >
            {operators.map(({ id, fullName }) => (
              <NativeSelectOption key={id} value={id}>
                {fullName}
              </NativeSelectOption>
            ))}
          </NativeSelect>
        </div>
        <div className="grid min-w-0 gap-1.5">
          <Label htmlFor="order-date">Empieza</Label>
          <Input id="order-date" name="plannedDate" type="date" defaultValue={order?.plannedDate ?? ''} />
        </div>
        <div className="grid min-w-0 gap-1.5">
          <Label htmlFor="order-notes">Notas</Label>
          <Input
            id="order-notes"
            name="notes"
            maxLength={1000}
            placeholder="Opcional"
            defaultValue={order?.notes ?? ''}
          />
        </div>
      </fieldset>
      {save.isError && <Warning>No se pudo guardar la orden: {save.error.message}.</Warning>}
      <div className="flex flex-wrap gap-2">
        <Button type="submit" disabled={save.isPending}>
          Guardar orden
        </Button>
        <Button variant="outline" disabled={save.isPending} onClick={onClose}>
          Cerrar
        </Button>
      </div>
    </form>
  )
}
