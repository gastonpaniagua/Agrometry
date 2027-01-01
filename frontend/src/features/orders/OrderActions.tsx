import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { apiFetch } from '@/api/client'
import type { WorkOrder } from '@/api/types'
import { Button } from '@/components/ui/button'
import { Warning } from '@/components/Warning'
import { orderPlace, orderTitle } from './orderInfo'

type Action = 'start' | 'pause' | 'finish' | 'cancel'

interface Props {
  order: WorkOrder
  canOperate: boolean
  canManage: boolean
  onEdit?: () => void
}

/** Terminar y cancelar piden confirmación porque no se pueden deshacer. */
export function OrderActions({ order, canOperate, canManage, onEdit }: Props) {
  const queryClient = useQueryClient()
  const [confirming, setConfirming] = useState<Action | null>(null)
  const change = useMutation({
    mutationFn: (action: Action) => apiFetch<WorkOrder>(`/work-orders/${order.id}/${action}`, { method: 'POST' }),
    // También si falla: otra persona pudo haber cambiado la orden.
    onSettled: () => {
      setConfirming(null)
      return queryClient.invalidateQueries({ queryKey: ['work-orders'] })
    },
  })

  if (!canOperate && !canManage) return null

  const name = `${orderTitle(order)}, ${orderPlace(order)}`
  const button = (action: Action, label: string, variant: 'default' | 'outline' | 'destructive' = 'outline') => (
    <Button
      variant={variant}
      aria-label={`${label}: ${name}`}
      disabled={change.isPending}
      onClick={() => change.mutate(action)}
    >
      {label}
    </Button>
  )
  const askButton = (action: Action, label: string) => (
    <Button
      variant="outline"
      aria-label={`${label}: ${name}`}
      disabled={change.isPending}
      onClick={() => setConfirming(action)}
    >
      {label}
    </Button>
  )

  return (
    <div className="flex flex-col gap-2">
      <div className="flex flex-wrap gap-2">
        {confirming ? (
          <>
            {confirming === 'finish'
              ? button('finish', 'Confirmar que terminó', 'default')
              : button('cancel', 'Confirmar cancelación', 'destructive')}
            <Button variant="outline" disabled={change.isPending} onClick={() => setConfirming(null)}>
              Volver
            </Button>
          </>
        ) : (
          <>
            {canOperate && order.status === 'PENDIENTE' && button('start', 'Iniciar')}
            {canOperate && order.status === 'EN_CURSO' && button('pause', 'Pausar')}
            {canOperate && order.status === 'PAUSADA' && button('start', 'Reanudar')}
            {canOperate && order.status !== 'PENDIENTE' && askButton('finish', 'Terminar')}
            {canManage && onEdit && (
              <Button variant="outline" aria-label={`Editar: ${name}`} onClick={onEdit}>
                Editar
              </Button>
            )}
            {canManage && askButton('cancel', 'Cancelar')}
          </>
        )}
      </div>
      {change.isError && <Warning>No se pudo cambiar la orden: {change.error.message}.</Warning>}
    </div>
  )
}
