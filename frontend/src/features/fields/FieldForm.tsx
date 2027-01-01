import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { apiFetch } from '@/api/client'
import type { Establishment, Field, FieldBoundary } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Warning } from '@/components/Warning'

interface Props {
  /** null para crear uno nuevo. */
  field: Field | null
  establishments: Establishment[]
  establishmentId: string
  onEstablishmentChange: (establishmentId: string) => void
  boundary: FieldBoundary | null
  onRedraw: () => void
  onSaved: (field: Field, removed: boolean) => void
  onCancel: () => void
}

export function FieldForm({
  field,
  establishments,
  establishmentId,
  onEstablishmentChange,
  boundary,
  onRedraw,
  onSaved,
  onCancel,
}: Props) {
  const queryClient = useQueryClient()
  const [confirmingRemoval, setConfirmingRemoval] = useState(false)
  const save = useMutation({
    mutationFn: (body: object) =>
      apiFetch<Field>(field ? `/fields/${field.id}` : '/fields', {
        method: field ? 'PUT' : 'POST',
        body: JSON.stringify(body),
      }),
    onSuccess: async (saved, body) => {
      await queryClient.invalidateQueries({ queryKey: ['fields'] })
      onSaved(saved, 'active' in body && body.active === false)
    },
  })

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const details = {
      name: form.get('name'),
      currentCrop: form.get('currentCrop') || null,
      notes: form.get('notes') || null,
      boundary,
    }
    save.mutate(field ? { ...details, active: true } : { ...details, establishmentId })
  }

  function handleRemoval() {
    if (!field) return
    if (!confirmingRemoval) {
      setConfirmingRemoval(true)
      return
    }
    // Se envía lo guardado: la baja no debe arrastrar cambios sin confirmar.
    const { name, currentCrop, notes, boundary: savedBoundary } = field
    save.mutate({ name, currentCrop, notes, boundary: savedBoundary, active: false })
  }

  return (
    <form
      aria-label={field ? `Editar ${field.name}` : 'Nuevo lote'}
      className="flex flex-col gap-4"
      onSubmit={handleSubmit}
    >
      <div className="flex flex-col gap-2 rounded-lg bg-background p-3.5 text-[15px]">
        {boundary ? (
          <>
            <p>
              Arrastrá los puntos para ajustar el límite. Los más claros, en medio de cada lado, agregan un punto. Para
              borrar uno, hacé clic derecho o mantenelo apretado.
            </p>
            <Button variant="outline" className="self-start" disabled={save.isPending} onClick={onRedraw}>
              Dibujar de nuevo
            </Button>
          </>
        ) : (
          <p>Marcá en el mapa cada esquina del lote. Para cerrarlo, volvé a tocar el primer punto.</p>
        )}
      </div>
      <fieldset disabled={save.isPending} className="grid min-w-0 gap-3">
        {field ? (
          <p>Establecimiento: {field.establishmentName}</p>
        ) : (
          <div className="grid gap-1.5">
            <Label htmlFor="field-establishment">Establecimiento</Label>
            <NativeSelect
              id="field-establishment"
              className="w-full"
              value={establishmentId}
              onChange={({ target }) => onEstablishmentChange(target.value)}
            >
              {establishments.map(({ id, name }) => (
                <NativeSelectOption key={id} value={id}>
                  {name}
                </NativeSelectOption>
              ))}
            </NativeSelect>
          </div>
        )}
        <div className="grid gap-1.5">
          <Label htmlFor="field-name">Nombre</Label>
          <Input id="field-name" name="name" required maxLength={120} defaultValue={field?.name} />
        </div>
        <div className="grid gap-1.5">
          <Label htmlFor="field-crop">Cultivo actual</Label>
          <Input id="field-crop" name="currentCrop" maxLength={60} defaultValue={field?.currentCrop ?? ''} />
        </div>
        <div className="grid gap-1.5">
          <Label htmlFor="field-notes">Notas</Label>
          <textarea
            id="field-notes"
            name="notes"
            rows={3}
            maxLength={1000}
            defaultValue={field?.notes ?? ''}
            className="w-full rounded-md border border-input bg-card px-3 py-2 text-base outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50"
          />
        </div>
      </fieldset>
      {save.isError && <Warning>No se pudo guardar el lote: {save.error.message}.</Warning>}
      <div className="flex flex-wrap gap-2">
        <Button type="submit" disabled={save.isPending || !boundary}>
          Guardar lote
        </Button>
        <Button variant="outline" disabled={save.isPending} onClick={onCancel}>
          Cancelar
        </Button>
        {field && (
          <Button variant="destructive" disabled={save.isPending} onClick={handleRemoval}>
            {confirmingRemoval ? 'Confirmar la baja' : 'Dar de baja'}
          </Button>
        )}
      </div>
    </form>
  )
}
