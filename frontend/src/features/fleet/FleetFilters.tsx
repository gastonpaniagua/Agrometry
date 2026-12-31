import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import type { MachineFilters } from './filters'
import { CONNECTION_LABELS, MACHINE_TYPE_LABELS, STATUS_INFO, STATUSES } from './status'

interface Props {
  filters: MachineFilters
  onChange: (filters: MachineFilters) => void
}

export function FleetFilters({ filters, onChange }: Props) {
  return (
    <div role="group" aria-label="Filtros" className="flex flex-wrap gap-2 max-sm:w-full">
      <FilterSelect
        label="Tipo"
        allLabel="Todos los tipos"
        value={filters.type}
        options={Object.entries(MACHINE_TYPE_LABELS)}
        onChange={(value) => onChange({ ...filters, type: value as MachineFilters['type'] })}
      />
      <FilterSelect
        label="Estado"
        allLabel="Todos los estados"
        value={filters.status}
        options={STATUSES.map((status) => [status, STATUS_INFO[status].label])}
        onChange={(value) => onChange({ ...filters, status: value as MachineFilters['status'] })}
      />
      <FilterSelect
        label="Conectividad"
        allLabel="Con y sin señal"
        value={filters.connection}
        options={Object.entries(CONNECTION_LABELS)}
        onChange={(value) => onChange({ ...filters, connection: value as MachineFilters['connection'] })}
      />
    </div>
  )
}

interface FilterSelectProps {
  label: string
  allLabel: string
  value: string
  options: [string, string][]
  onChange: (value: string) => void
}

function FilterSelect({ label, allLabel, value, options, onChange }: FilterSelectProps) {
  return (
    <NativeSelect
      aria-label={label}
      className="max-sm:w-full"
      value={value}
      onChange={(event) => onChange(event.target.value)}
    >
      <NativeSelectOption value="">{allLabel}</NativeSelectOption>
      {options.map(([option, text]) => (
        <NativeSelectOption key={option} value={option}>
          {text}
        </NativeSelectOption>
      ))}
    </NativeSelect>
  )
}
