import type { CurrentUser } from '@/api/types'

/** Solo deciden qué se muestra: el backend valida cada operación. */
export const canServiceMachines = (user: CurrentUser | undefined) =>
  user !== undefined && ['ADMIN', 'FLEET_MANAGER', 'TECHNICIAN'].includes(user.role)

export const canManageFleet = (user: CurrentUser | undefined) =>
  user !== undefined && ['ADMIN', 'FLEET_MANAGER'].includes(user.role)
