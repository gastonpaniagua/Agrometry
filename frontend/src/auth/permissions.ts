import type { CurrentUser, Operator, WorkOrder } from '@/api/types'

/** Solo deciden qué se muestra: el backend valida cada operación. */
export const canServiceMachines = (user: CurrentUser | undefined) =>
  user !== undefined && ['ADMIN', 'FLEET_MANAGER', 'TECHNICIAN'].includes(user.role)

export const canManageFleet = (user: CurrentUser | undefined) =>
  user !== undefined && ['ADMIN', 'FLEET_MANAGER'].includes(user.role)

/** El operador solo maneja las órdenes de la ficha vinculada a su usuario. */
export const canOperateOrder = (user: CurrentUser | undefined, order: WorkOrder, operators: Operator[]) =>
  canManageFleet(user) ||
  (user?.role === 'OPERATOR' && operators.some(({ id, userId }) => id === order.operatorId && userId === user.id))
