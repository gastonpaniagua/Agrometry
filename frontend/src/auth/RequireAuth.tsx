import { Navigate, Outlet, useLocation } from 'react-router'
import { useSession } from './session'

export function RequireAuth() {
  const { token } = useSession()
  const { pathname } = useLocation()
  return token ? <Outlet /> : <Navigate to="/login" replace state={{ from: pathname }} />
}
