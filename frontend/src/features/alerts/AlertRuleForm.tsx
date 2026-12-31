import { useMutation, useQueryClient } from '@tanstack/react-query'
import type { FormEvent } from 'react'
import { apiFetch } from '@/api/client'
import type { AlertRule, AlertRuleUpdate, AlertSeverity } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Warning } from '@/components/Warning'
import { ALERT_INFO, CONDITION_LABELS, SEVERITY_LABELS } from './alertInfo'

const SOURCE_LABELS: Record<AlertRule['source'], string> = {
  INICIAL: 'Valor inicial',
  ORGANIZACION: 'Cambiada para toda la flota',
  MAQUINA: 'Cambiada solo para esta máquina',
}

interface Props {
  rule: AlertRule
  /** Vacío para la regla general. */
  machineId: string
  readOnly: boolean
}

export function AlertRuleForm({ rule, machineId, readOnly }: Props) {
  const queryClient = useQueryClient()
  const save = useMutation({
    // Sin cambios vuelve a la regla de la que depende esta.
    mutationFn: (update: AlertRuleUpdate | null) =>
      apiFetch<AlertRule>(
        `/alert-rules/${rule.type}${machineId ? `?machineId=${encodeURIComponent(machineId)}` : ''}`,
        update ? { method: 'PUT', body: JSON.stringify(update) } : { method: 'DELETE' },
      ),
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: ['alert-rules'] }),
        queryClient.invalidateQueries({ queryKey: ['alerts'] }),
      ]),
  })

  const { label, unit, purpose } = ALERT_INFO[rule.type]
  const id = `rule-${rule.type}`
  const isOwn = rule.source === (machineId ? 'MAQUINA' : 'ORGANIZACION')

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    save.mutate({
      threshold: rule.condition ? Number(form.get('threshold')) : null,
      minDurationSeconds: rule.condition ? Number(form.get('duration')) : null,
      severity: form.get('severity') as AlertSeverity,
      enabled: form.get('enabled') === 'on',
    })
  }

  return (
    <form
      // Al cambiar la regla guardada, los campos se rearman con los valores nuevos.
      key={JSON.stringify(rule)}
      aria-labelledby={id}
      className="flex flex-col gap-3 rounded-lg bg-card p-5"
      onSubmit={handleSubmit}
    >
      <fieldset
        disabled={readOnly || save.isPending}
        className="flex min-w-0 flex-wrap items-end gap-x-5 gap-y-3.5"
      >
        <div className="flex flex-[2_1_300px] flex-col gap-0.5 self-center">
          <h2 id={id} className="text-xl leading-tight font-bold">
            {label}
          </h2>
          <p className="text-muted-foreground">{purpose}</p>
          <p
            className={`text-[15px] font-semibold ${rule.source === 'INICIAL' ? 'text-muted-foreground' : 'text-warning'}`}
          >
            {SOURCE_LABELS[rule.source]}
          </p>
          {isOwn && !readOnly && (
            <button
              type="button"
              className="min-h-11 cursor-pointer self-start font-semibold text-primary underline underline-offset-4"
              onClick={() => save.mutate(null)}
            >
              {machineId ? 'Usar la de la flota' : 'Volver al valor inicial'}
            </button>
          )}
        </div>
        {rule.condition ? (
          <>
            <div className="grid flex-[1_1_140px] gap-1.5">
              <Label htmlFor={`${id}-threshold`}>
                {CONDITION_LABELS[rule.condition]} ({unit})
              </Label>
              <Input
                id={`${id}-threshold`}
                name="threshold"
                type="number"
                min={0}
                step="any"
                required
                defaultValue={rule.threshold ?? ''}
              />
            </div>
            <div className="grid flex-[1_1_140px] gap-1.5">
              <Label htmlFor={`${id}-duration`}>Durante (segundos)</Label>
              <Input
                id={`${id}-duration`}
                name="duration"
                type="number"
                min={0}
                max={3600}
                required
                defaultValue={rule.minDurationSeconds ?? ''}
              />
            </div>
          </>
        ) : (
          <p className="flex-[2_1_288px] self-center text-muted-foreground">
            Avisa cuando la máquina supera el tiempo máximo sin mensajes.
          </p>
        )}
        <div className="grid flex-[1_1_150px] gap-1.5">
          <Label htmlFor={`${id}-severity`}>Severidad</Label>
          <NativeSelect id={`${id}-severity`} name="severity" className="w-full" defaultValue={rule.severity}>
            {Object.entries(SEVERITY_LABELS).map(([value, text]) => (
              <NativeSelectOption key={value} value={value}>
                {text}
              </NativeSelectOption>
            ))}
          </NativeSelect>
        </div>
        <Label className="min-h-11 gap-2.5 text-base">
          <input
            type="checkbox"
            name="enabled"
            className="size-[22px] accent-primary"
            defaultChecked={rule.enabled}
          />
          Activa
        </Label>
        {!readOnly && <Button type="submit">Guardar</Button>}
      </fieldset>
      {save.isError && <Warning>No se pudo guardar la regla: {save.error.message}.</Warning>}
      {save.isSuccess && (
        <p role="status" className="font-semibold text-primary">
          Regla guardada.
        </p>
      )}
    </form>
  )
}
