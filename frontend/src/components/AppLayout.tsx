import { useQuery } from '@tanstack/react-query'
import { Bell, LogOut, Sprout } from 'lucide-react'
import { Suspense } from 'react'
import { Link, NavLink, Outlet } from 'react-router'
import { activeAlertsQuery, currentUserQuery } from '@/api/queries'
import { closeSession } from '@/auth/session'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'

export function AppLayout() {
  const { data: user } = useQuery(currentUserQuery)
  const { data: alerts } = useQuery(activeAlertsQuery)

  return (
    <div className="flex min-h-svh flex-col bg-muted lg:h-svh">
      <header className="flex items-center gap-3 border-b bg-card px-4 py-2.5">
        <Link to="/" className="flex items-center gap-2 font-semibold">
          <Sprout className="size-5 text-primary" aria-hidden="true" />
          Agrometry
        </Link>
        {user && <span className="truncate text-sm text-muted-foreground">{user.organizationName}</span>}
        <div className="ml-auto flex items-center gap-3">
          <NavLink
            to="/alertas"
            className="flex items-center gap-1.5 rounded-md px-2 py-1 text-sm outline-none hover:bg-muted focus-visible:bg-muted aria-[current=page]:bg-muted aria-[current=page]:font-medium"
          >
            <Bell className="size-4" aria-hidden="true" />
            Alertas
            {alerts && alerts.length > 0 && (
              <Badge variant="destructive" className="tabular-nums">
                {alerts.length}
                <span className="sr-only">activas</span>
              </Badge>
            )}
          </NavLink>
          {user && <span className="hidden text-sm sm:inline">{user.fullName}</span>}
          <Button variant="outline" size="sm" onClick={closeSession}>
            <LogOut aria-hidden="true" />
            Salir
          </Button>
        </div>
      </header>
      <Suspense fallback={<p className="p-4 text-sm text-muted-foreground">Cargando…</p>}>
        <Outlet />
      </Suspense>
    </div>
  )
}
