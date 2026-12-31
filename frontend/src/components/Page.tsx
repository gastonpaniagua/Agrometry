import type { ReactNode } from 'react'

/** Contenedor de las pantallas que no son el mapa a pantalla completa. */
export function Page({ children }: { children: ReactNode }) {
  return (
    <main className="mx-auto flex w-full max-w-[1480px] flex-col gap-5 px-4 pt-6 pb-10 sm:px-6">{children}</main>
  )
}
