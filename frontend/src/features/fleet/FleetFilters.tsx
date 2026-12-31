import { Label } from '@/components/ui/label'
import { NativeSelect, NativeSelectOption } from '@/components/ui/native-select'
import type { MachineFilters } from './filters'
import { CONNECTION_LABELS, MACHINE_TYPE_LABELS, STATUS_INFO, STATUSES } from './status'

interface Props {
  filters: MachineFilters
  onChange: (filters: MachineFilters) => void
}

export function FleetFilters({ filters, onChange }: Props) {
  return (
    <div className="grid grid-cols-1 gap-2 sm:grid-cols-3 lg:grid-cols-1">
      <FilterSelect
        id="filter-type"
        label="Tipo"
        value={filters.type}
        options={Object.entries(MACHINE_TYPE_LABELS)}
        onChange={(value) => onChange({ ...filters, type: value as MachineFilters['type'] })}
      />
      <FilterSelect
        id="filter-status"
        label="Estado"
        value={filters.status}
        options={STATUSES.map((status) => [status, STATUS_INFO[status].label])}
        onChange={(value) => onChange({ ...filters, status: value as MachineFilters['status'] })}
      />
      <FilterSelect
        id="filter-connection"
        label="Conectividad"
        value={filters.connection}
        options={Object.entries(CONNECTION_LABELS)}
        onChange={(value) => onChange({ ...filters, connection: value as MachineFilters['connection'] })}
      />
    </div>
  )
}

interface FilterSelectProps {
  id: string
  label: string
  value: string
  options: [string, string][]
  onChange: (value: string) => void
}

function FilterSelect({ id, label, value, options, onChange }: FilterSelectProps) {
  return (
    <div className="grid grid-cols-[6.5rem_1fr] items-center gap-2 sm:grid-cols-1 lg:grid-cols-[6.5rem_1fr]">
      <Label htmlFor={id}>{label}</Label>
      <NativeSelect id={id} className="w-full" value={value} onChange={(event) => onChange(event.target.value)}>
        <NativeSelectOption value="">Todos</NativeSelectOption>
        {options.map(([option, text]) => (
          <NativeSelectOption key={option} value={option}>
            {text}
          </NativeSelectOption>
        ))}
      </NativeSelect>
    </div>
  )
}
