import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Navigate } from 'react-router'
import { currentUserQuery, establishmentsQuery, fieldsQuery } from '@/api/queries'
import type { Establishment, Field, FieldBoundary } from '@/api/types'
import { canManageFleet } from '@/auth/permissions'
import { BackLink } from '@/components/BackLink'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { Warning } from '@/components/Warning'
import { BaseMap, FitBounds } from '@/features/map/BaseMap'
import { fieldRings } from '@/features/map/geometry'
import { formatNumber } from '@/lib/format'
import { FieldDrawing } from './FieldDrawing'
import { FieldForm } from './FieldForm'

interface Draft {
  /** null para un lote nuevo. */
  field: Field | null
  establishmentId: string
  boundary: FieldBoundary | null
}

export default function FieldsPage() {
  const user = useQuery(currentUserQuery)
  const fields = useQuery(fieldsQuery)
  const establishments = useQuery(establishmentsQuery)

  if (user.data && !canManageFleet(user.data)) {
    return <Navigate to="/" replace />
  }

  const error = user.error ?? fields.error ?? establishments.error
  return (
    <main className="flex flex-1 flex-col lg:flex-row">
      {user.data && fields.data && establishments.data ? (
        <FieldsEditor fields={fields.data} establishments={establishments.data} />
      ) : (
        <div className="flex-1 p-4">
          {error ? (
            <Warning>No se pudieron cargar los lotes: {error.message}.</Warning>
          ) : (
            <>
              <p className="sr-only" role="status">
                Cargando los lotes…
              </p>
              <Skeleton className="h-[560px]" />
            </>
          )}
        </div>
      )}
    </main>
  )
}

function FieldsEditor({ fields, establishments }: { fields: Field[]; establishments: Establishment[] }) {
  const [draft, setDraft] = useState<Draft | null>(null)
  const [notice, setNotice] = useState('')
  const editedId = draft?.field?.id

  function startDraft(field: Field | null) {
    setNotice('')
    setDraft({
      field,
      establishmentId: field?.establishmentId ?? establishments[0].id,
      boundary: field?.boundary ?? null,
    })
  }

  function finishDraft(saved: Field, removed: boolean) {
    setNotice(
      removed ? `${saved.name} se dio de baja.` : `${saved.name} guardado: ${formatNumber(saved.areaHectares)} ha.`,
    )
    setDraft(null)
  }

  const visible = draft?.field
    ? [draft.field]
    : fields.filter(({ establishmentId }) => !draft || establishmentId === draft.establishmentId)

  return (
    <>
      <div className="relative isolate min-h-[420px] flex-1 overflow-hidden bg-land lg:min-h-[560px]">
        <BaseMap fields={fields.filter(({ id }) => id !== editedId)} onFieldSelect={draft ? undefined : startDraft}>
          {draft && (
            <FieldDrawing
              boundary={draft.boundary}
              onChange={(boundary) => setDraft((current) => current && { ...current, boundary })}
            />
          )}
          <FitBounds
            points={visible.flatMap((field) => fieldRings(field).flat())}
            trigger={editedId ?? draft?.establishmentId}
            ready
          />
        </BaseMap>
      </div>
      <section aria-label="Lotes" className="flex flex-col gap-4 bg-card p-4 lg:w-[380px] lg:shrink-0 lg:p-5">
        <div className="flex flex-col gap-1">
          <BackLink to="/">Volver a la flota</BackLink>
          <h1 className="text-3xl leading-tight font-bold">{draft ? (draft.field?.name ?? 'Nuevo lote') : 'Lotes'}</h1>
        </div>
        <p role="status" className="font-semibold text-success empty:hidden">
          {notice}
        </p>
        {draft ? (
          <FieldForm
            field={draft.field}
            establishments={establishments}
            establishmentId={draft.establishmentId}
            onEstablishmentChange={(establishmentId) => setDraft({ ...draft, establishmentId })}
            boundary={draft.boundary}
            onRedraw={() => setDraft({ ...draft, boundary: null })}
            onSaved={finishDraft}
            onCancel={() => setDraft(null)}
          />
        ) : establishments.length === 0 ? (
          <p>Para dibujar un lote hace falta tener cargado al menos un establecimiento.</p>
        ) : (
          <>
            <p className="text-muted-foreground">Elegí un lote en el mapa o en la lista para corregir su límite.</p>
            <Button className="self-start" onClick={() => startDraft(null)}>
              Dibujar un lote
            </Button>
            <FieldList fields={fields} onSelect={startDraft} />
          </>
        )}
      </section>
    </>
  )
}

function FieldList({ fields, onSelect }: { fields: Field[]; onSelect: (field: Field) => void }) {
  const establishments = new Map(fields.map((field) => [field.establishmentId, field.establishmentName]))
  return [...establishments].map(([id, name]) => (
    <div key={id} className="flex flex-col gap-1.5">
      <h2 className="text-lg font-bold">{name}</h2>
      <ul className="flex flex-col gap-1.5">
        {fields.filter(({ establishmentId }) => establishmentId === id).map((field) => (
          <li key={field.id}>
            <button
              type="button"
              onClick={() => onSelect(field)}
              className="flex min-h-[52px] w-full cursor-pointer items-center justify-between gap-3 rounded-md bg-background px-3.5 py-2 text-left hover:bg-muted"
            >
              <span>
                <strong className="block leading-tight">{field.name}</strong>
                <span className="text-sm">{field.currentCrop ?? 'Sin cultivo'}</span>
              </span>
              <span className="tabular-nums">{formatNumber(field.areaHectares)} ha</span>
            </button>
          </li>
        ))}
      </ul>
    </div>
  ))
}
