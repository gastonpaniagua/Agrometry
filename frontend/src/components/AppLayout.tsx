import { useQuery } from '@tanstack/react-query'
import { LogOut, Sprout } from 'lucide-react'
import { Suspense } from 'react'
import { Link, Outlet } from 'react-router'
import { currentUserQuery } from '@/api/queries'
import { closeSession } from '@/auth/session'
import { Button } from '@/components/ui/button'

export function AppLayout() {
  const { data: user } = useQuery(currentUserQuery)

  return (
    <div className="flex min-h-svh flex-col bg-muted lg:h-svh">
      <header className="flex items-center gap-3 border-b bg-card px-4 py-2.5">
        <Link to="/" className="flex items-center gap-2 font-semibold">
          <Sprout className="size-5 text-primary" aria-hidden="true" />
          Agrometry
        </Link>
        {user && <span className="truncate text-sm text-muted-foreground">{user.organizationName}</span>}
        <div className="ml-auto flex items-center gap-3">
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
