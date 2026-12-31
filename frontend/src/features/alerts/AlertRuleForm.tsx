import { useMutation, useQueryClient } from '@tanstack/react-query'
import type { FormEvent } from 'react'
import { apiFetch } from '@/api/client'
import type { AlertRule, AlertRuleUpdate, AlertSeverity } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import { Warning } from '@/components/Warning'
import { ALERT_INFO, CONDITION_LABELS, SEVERITY_LABELS } from './alertInfo'

const SOURCE_LABELS: Record<AlertRule['source'], string> = {
  INICIAL: 'Valor inicial',
  ORGANIZACION: 'Toda la flota',
  MAQUINA: 'Solo esta máquina',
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

  const { label, unit } = ALERT_INFO[rule.type]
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
      className="grid gap-3 rounded-xl bg-card p-3 ring-1 ring-foreground/10"
      onSubmit={handleSubmit}
    >
      <div className="flex flex-wrap items-center gap-2">
        <h2 id={id} className="font-medium">
          {label}
        </h2>
        <Badge variant="outline">{SOURCE_LABELS[rule.source]}</Badge>
      </div>
      <fieldset disabled={readOnly || save.isPending} className="flex flex-wrap items-end gap-3">
        {rule.condition && (
          <>
            <div className="grid gap-1.5">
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
                className="w-32"
                defaultValue={rule.threshold ?? ''}
              />
            </div>
            <div className="grid gap-1.5">
              <Label htmlFor={`${id}-duration`}>Durante (segundos)</Label>
              <Input
                id={`${id}-duration`}
                name="duration"
                type="number"
                min={0}
                max={3600}
                required
                className="w-32"
                defaultValue={rule.minDurationSeconds ?? ''}
              />
            </div>
          </>
        )}
        <div className="grid gap-1.5">
          <Label htmlFor={`${id}-severity`}>Severidad</Label>
          <NativeSelect id={`${id}-severity`} name="severity" defaultValue={rule.severity}>
            {Object.entries(SEVERITY_LABELS).map(([value, text]) => (
              <NativeSelectOption key={value} value={value}>
                {text}
              </NativeSelectOption>
            ))}
          </NativeSelect>
        </div>
        <Label className="h-8">
          <input type="checkbox" name="enabled" className="size-4 accent-primary" defaultChecked={rule.enabled} />
          Activa
        </Label>
        {!readOnly && (
          <div className="flex gap-2">
            <Button type="submit" size="sm">
              Guardar
            </Button>
            {isOwn && (
              <Button type="button" size="sm" variant="outline" onClick={() => save.mutate(null)}>
                {machineId ? 'Usar la de la flota' : 'Volver al valor inicial'}
              </Button>
            )}
          </div>
        )}
      </fieldset>
      {save.isError && <Warning>No se pudo guardar la regla: {save.error.message}.</Warning>}
      {save.isSuccess && (
        <p role="status" className="text-sm text-muted-foreground">
          Regla guardada.
        </p>
      )}
    </form>
  )
}
