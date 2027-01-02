import { useQuery } from '@tanstack/react-query'
import { Download } from 'lucide-react'
import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { usageReportQuery } from '@/api/queries'
import { Page } from '@/components/Page'
import { Button } from '@/components/ui/button'
import { Skeleton } from '@/components/ui/skeleton'
import { Warning } from '@/components/Warning'
import { downloadCsv } from '@/lib/csv'
import { formatPeriod } from '@/lib/format'
import { parsePeriod } from '@/lib/reportPeriod'
import { PeriodPicker } from './PeriodPicker'
import { UsageBars } from './UsageBars'
import { usageCsv, usageCsvName } from './usageCsv'
import { UsageSummary } from './UsageSummary'
import { UsageTable } from './UsageTable'

export default function ReportsPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const [now] = useState(() => Date.now())
  const period = parsePeriod(searchParams, now)
  const report = useQuery(usageReportQuery(period.from, period.to))

  return (
    <Page>
      <div className="flex flex-wrap items-start justify-between gap-x-8 gap-y-4">
        <div className="flex flex-col gap-1">
          <h1 className="text-3xl leading-tight font-bold">Uso de la flota</h1>
          <p className="text-muted-foreground">{formatPeriod(period.from, period.to)}</p>
        </div>
        <PeriodPicker period={period} onChange={setSearchParams} />
      </div>
      {report.isError && <Warning>No se pudo cargar el reporte: {report.error.message}.</Warning>}
      {report.isPending && <Skeleton className="h-96" />}
      {report.data &&
        (report.data.totals.engineHours === 0 ? (
          <p className="rounded-lg bg-card p-5 text-muted-foreground">
            No hay actividad registrada en este período. Probá con otras fechas.
          </p>
        ) : (
          <>
            <UsageSummary {...report.data} />
            <UsageBars machines={report.data.machines} />
            <UsageTable {...report.data} />
            <Button
              variant="outline"
              className="self-start"
              onClick={() => downloadCsv(usageCsvName(report.data), usageCsv(report.data))}
            >
              <Download aria-hidden />
              Exportar CSV
            </Button>
          </>
        ))}
    </Page>
  )
}
