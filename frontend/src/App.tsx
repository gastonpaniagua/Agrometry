import { QueryClientProvider } from '@tanstack/react-query'
import { lazy, useEffect, useState } from 'react'
import { BrowserRouter, Navigate, Route, Routes } from 'react-router'
import { createQueryClient } from '@/api/queryClient'
import { LoginPage } from '@/auth/LoginPage'
import { RequireAuth } from '@/auth/RequireAuth'
import { getToken, subscribeToSession } from '@/auth/session'
import { AppLayout } from '@/components/AppLayout'

const FleetPage = lazy(() => import('@/features/fleet/FleetPage'))
const AlertsPage = lazy(() => import('@/features/alerts/AlertsPage'))
const AlertRulesPage = lazy(() => import('@/features/alerts/AlertRulesPage'))
const MaintenancePage = lazy(() => import('@/features/maintenance/MaintenancePage'))
const OrdersPage = lazy(() => import('@/features/orders/OrdersPage'))
const ReportsPage = lazy(() => import('@/features/reports/ReportsPage'))
const FieldsPage = lazy(() => import('@/features/fields/FieldsPage'))
const MachinePage = lazy(() => import('@/features/machine/MachinePage'))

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
              <Route index element={<FleetPage />} />
              <Route path="maquinas/:machineId" element={<MachinePage />} />
              <Route path="lotes" element={<FieldsPage />} />
              <Route path="alertas" element={<AlertsPage />} />
              <Route path="alertas/reglas" element={<AlertRulesPage />} />
              <Route path="mantenimiento" element={<MaintenancePage />} />
              <Route path="ordenes" element={<OrdersPage />} />
              <Route path="reportes" element={<ReportsPage />} />
            </Route>
          </Route>
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </BrowserRouter>
    </QueryClientProvider>
  )
}
