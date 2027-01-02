import { useState, type FormEvent } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { MAX_PERIOD_DAYS, PERIOD_PRESETS, periodError, type ReportPeriod } from '@/lib/reportPeriod'
import { localDate } from '@/lib/timeRange'

interface Props {
  period: ReportPeriod
  /** Los parámetros de la URL que describen el período. */
  onChange: (params: Record<string, string>) => void
}

export function PeriodPicker({ period, onChange }: Props) {
  const [isChoosing, setIsChoosing] = useState(false)
  const isCustom = period.preset === null

  return (
    <div className="flex flex-col gap-3 sm:items-end">
      <div role="group" aria-label="Período" className="flex flex-wrap gap-2">
        {Object.entries(PERIOD_PRESETS).map(([preset, days]) => (
          <Button
            key={preset}
            variant={period.preset === preset ? 'highlight' : 'outline'}
            aria-pressed={period.preset === preset}
            onClick={() => {
              setIsChoosing(false)
              onChange({ periodo: preset })
            }}
          >
            Últimos {days} días
          </Button>
        ))}
        <Button
          variant={isCustom ? 'highlight' : 'outline'}
          aria-pressed={isCustom}
          aria-expanded={isChoosing}
          onClick={() => setIsChoosing(!isChoosing)}
        >
          Elegir fechas
        </Button>
      </div>
      {isChoosing && (
        <DatesForm
          period={period}
          onSubmit={(desde, hasta) => {
            setIsChoosing(false)
            onChange({ desde, hasta })
          }}
        />
      )}
    </div>
  )
}

interface DatesFormProps {
  period: ReportPeriod
  onSubmit: (from: string, to: string) => void
}

function DatesForm({ period, onSubmit }: DatesFormProps) {
  const [today] = useState(() => localDate(Date.now()))
  const [error, setError] = useState<string | null>(null)

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const from = String(form.get('from'))
    const to = String(form.get('to'))
    const problem = periodError(from, to, Date.now())
    setError(problem)
    if (!problem) onSubmit(from, to)
  }

  return (
    <form
      aria-label="Elegir fechas"
      noValidate
      className="flex flex-col gap-2 rounded-lg bg-card p-4"
      onSubmit={handleSubmit}
    >
      <div className="flex flex-wrap items-end gap-3">
        <div className="grid gap-1.5">
          <Label htmlFor="report-from">Desde</Label>
          <Input id="report-from" name="from" type="date" className="w-auto" max={today} defaultValue={period.from} />
        </div>
        <div className="grid gap-1.5">
          <Label htmlFor="report-to">Hasta</Label>
          <Input id="report-to" name="to" type="date" className="w-auto" max={today} defaultValue={period.to} />
        </div>
        <Button type="submit">Ver período</Button>
      </div>
      {error ? (
        <p role="alert" className="font-semibold text-critical">
          {error}.
        </p>
      ) : (
        <p className="text-sm text-muted-foreground">Hasta {MAX_PERIOD_DAYS} días.</p>
      )}
    </form>
  )
}
