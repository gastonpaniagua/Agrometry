import { useQuery } from '@tanstack/react-query'
import { Suspense, type ReactNode } from 'react'
import { Link, Outlet, useLocation } from 'react-router'
import { activeAlertsQuery, currentUserQuery } from '@/api/queries'
import { closeSession } from '@/auth/session'
import { formatShortTime } from '@/lib/format'

export function AppLayout() {
  const { data: user } = useQuery(currentUserQuery)
  const { data: alerts, dataUpdatedAt } = useQuery(activeAlertsQuery)
  const { pathname } = useLocation()

  return (
    <div className="flex min-h-svh flex-col">
      <header className="flex flex-wrap items-center gap-x-2 gap-y-1 bg-foreground px-4 py-2 text-background sm:gap-x-7 sm:px-6">
        <Link to="/" className="text-[22px] font-bold">
          Agrometry
        </Link>
        <nav aria-label="Principal" className="flex flex-wrap max-sm:order-last max-sm:w-full sm:gap-x-1">
          <NavItem to="/" active={pathname === '/' || pathname.startsWith('/maquinas') || pathname === '/lotes'}>
            Flota
          </NavItem>
          <NavItem
            to="/alertas"
            active={pathname.startsWith('/alertas')}
            badge={
              alerts &&
              alerts.length > 0 && (
                <span className="rounded-[10px] bg-[#c81e1e] px-2 py-px text-sm font-bold text-white tabular-nums">
                  {alerts.length}
                  <span className="sr-only"> activas</span>
                </span>
              )
            }
          >
            Alertas
          </NavItem>
          <NavItem to="/mantenimiento" active={pathname.startsWith('/mantenimiento')}>
            Mantenimiento
          </NavItem>
          <NavItem to="/ordenes" active={pathname.startsWith('/ordenes')}>
            Órdenes
          </NavItem>
          <NavItem to="/reportes" active={pathname.startsWith('/reportes')}>
            Reportes
          </NavItem>
        </nav>
        <div className="ml-auto flex flex-wrap items-center gap-x-4 text-[15px] text-[#cfd9d0]">
          {user && (
            <span className="max-sm:hidden">
              {user.organizationName}
              {dataUpdatedAt > 0 && `, actualizado ${formatShortTime(dataUpdatedAt)}`}
            </span>
          )}
          {user && <span className="max-lg:hidden">{user.fullName}</span>}
          <button
            type="button"
            onClick={closeSession}
            className="min-h-11 cursor-pointer rounded-md px-2 font-semibold text-white hover:underline"
          >
            Salir
          </button>
        </div>
      </header>
      <Suspense fallback={<p className="p-6 text-muted-foreground">Cargando…</p>}>
        <Outlet />
      </Suspense>
    </div>
  )
}

interface NavItemProps {
  to: string
  active: boolean
  badge?: ReactNode
  children: string
}

function NavItem({ to, active, badge, children }: NavItemProps) {
  return (
    <Link
      to={to}
      aria-current={active ? 'page' : undefined}
      className={`flex min-h-11 items-center gap-1.5 px-1.5 sm:gap-2 sm:px-3 ${active ? 'font-semibold text-white' : 'text-[#cfd9d0] hover:text-white'}`}
    >
      <span className={active ? 'underline decoration-3 underline-offset-8' : ''}>{children}</span>
      {badge}
    </Link>
  )
}
