import type { Establishment } from '@/api/types'

interface Props {
  establishments: Establishment[]
  /** Máquinas dentro de los lotes de cada establecimiento. */
  machineCounts: Map<string, number>
  totalMachines: number
  /** null para toda la flota; undefined si el mapa muestra otra cosa. */
  activeId: string | null | undefined
  onChange: (establishmentId: string | null) => void
}

export function EstablishmentTabs({ establishments, machineCounts, totalMachines, activeId, onChange }: Props) {
  return (
    <div
      role="group"
      aria-label="Campo que se ve en el mapa"
      className="absolute top-4 left-4 flex max-w-[calc(100%-2rem)] gap-2 overflow-x-auto rounded-md [scrollbar-width:none]"
    >
      <Tab name="Toda la flota" detail={count(totalMachines)} active={activeId === null} onClick={() => onChange(null)} />
      {establishments.map(({ id, name, locality }) => (
        <Tab
          key={id}
          name={name}
          detail={[locality?.split(',')[0], count(machineCounts.get(id) ?? 0)].filter(Boolean).join(', ')}
          active={activeId === id}
          onClick={() => onChange(id)}
        />
      ))}
    </div>
  )
}

const count = (machines: number) => (machines === 1 ? '1 máquina' : `${machines} máquinas`)

interface TabProps {
  name: string
  detail: string
  active: boolean
  onClick: () => void
}

function Tab({ name, detail, active, onClick }: TabProps) {
  return (
    <button
      type="button"
      aria-pressed={active}
      onClick={onClick}
      className="min-h-[52px] shrink-0 cursor-pointer rounded-md bg-card px-3.5 py-2 text-left -outline-offset-3 aria-pressed:bg-highlight"
    >
      <strong className="block text-[17px] leading-tight">{name}</strong>
      <span className="text-sm">{detail}</span>
    </button>
  )
}
