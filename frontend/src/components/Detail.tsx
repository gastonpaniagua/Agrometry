import type { ReactNode } from 'react'

interface Props {
  label: string
  className?: string
  children: ReactNode
}

/** Un dato con su nombre arriba; va dentro de un `dl`. */
export function Detail({ label, className = '', children }: Props) {
  return (
    <div className="min-w-0">
      <dt className="text-sm text-muted-foreground">{label}</dt>
      <dd className={`text-lg leading-snug font-semibold ${className}`}>{children}</dd>
    </div>
  )
}
