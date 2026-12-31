import { QueryClientProvider } from '@tanstack/react-query'
import { lazy, Suspense, useEffect, useState } from 'react'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router'
import { createQueryClient } from '@/api/queryClient'
import { LoginPage } from '@/auth/LoginPage'
import { RequireAuth } from '@/auth/RequireAuth'
import { getToken, subscribeToSession } from '@/auth/session'
import { AppLayout } from '@/components/AppLayout'

const FleetPage = lazy(() => import('@/features/fleet/FleetPage'))

export default function App() {
  const [queryClient] = useState(createQueryClient)

  // Sin esto, quien ingrese después vería por un instante los datos de la organización anterior.
  useEffect(
    () =>
      subscribeToSession(() => {
        if (!getToken()) {
          queryClient.clear()
        }
      }),
    [queryClient],
  )

  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route element={<RequireAuth />}>
            <Route element={<AppLayout />}>
              <Route
                index
                element={
                  <Suspense fallback={<p className="p-4 text-sm text-muted-foreground">Cargando…</p>}>
                    <FleetPage />
                  </Suspense>
                }
              />
            </Route>
          </Route>
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </QueryClientProvider>
  )
}
