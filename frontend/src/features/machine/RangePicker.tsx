import { useState } from 'react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { isPreset, localDate, PRESETS, type TimeRange } from '@/lib/timeRange'

interface Props {
  range: TimeRange
  onChange: (range: TimeRange) => void
}

export function RangePicker({ range, onChange }: Props) {
  const [today] = useState(() => localDate(Date.now()))

  return (
    <div role="group" aria-label="Período" className="flex flex-wrap items-center gap-2">
      {Object.entries(PRESETS).map(([preset, hours]) => (
        <Button
          key={preset}
          variant={range === preset ? 'highlight' : 'outline'}
          aria-pressed={range === preset}
          onClick={() => onChange(preset)}
        >
          {hours === 1 ? 'Última hora' : `Últimas ${hours} h`}
        </Button>
      ))}
      <Input
        type="date"
        aria-label="Día completo"
        className={`w-auto font-semibold ${isPreset(range) ? '' : 'border-highlight bg-highlight'}`}
        max={today}
        value={isPreset(range) ? '' : range}
        onChange={({ target }) => target.value && onChange(target.value)}
      />
    </div>
  )
}
