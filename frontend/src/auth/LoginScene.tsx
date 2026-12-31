import { useEffect, useState } from 'react'
import type { OperationalStatus } from '@/api/types'
import { STATUS_INFO } from '@/features/fleet/status'
import { useMediaQuery } from '@/lib/useMediaQuery'
import { fieldRoute, routeProgress, type FieldRoute } from './fieldRoute'

const FRAME_SECONDS = 1 / 30
const LOOP_SECONDS = 135
/** Instante con los dos lotes a medio trabajar, para quien prefiere no ver animaciones. */
const STILL_SECONDS = 30

const TRACTOR_SECONDS = 125
const SPRAYER_SECONDS = 56
const SPRAYER_STOP = { at: 16, seconds: 5 }

const CORN_PATH = 'M175 514L635 571L671 157L211 100Z'
const SOY_PATH = 'M675 576L1094 628L1130 214L710 162Z'
const CORN_ROUTE = fieldRoute([[211, 100], [671, 157], [635, 571], [175, 514]], 8)
const SOY_ROUTE = fieldRoute([[710, 162], [1130, 214], [1094, 628], [675, 576]], 4)

/** Fondo del ingreso: dos máquinas ficticias completan sus lotes. */
export function LoginScene() {
  const reducedMotion = useMediaQuery('(prefers-reduced-motion: reduce)')
  const narrow = useMediaQuery('(max-width: 699px)')
  const [paused, setPaused] = useState<boolean | null>(null)
  const running = !(paused ?? reducedMotion)
  const seconds = useClock(running, reducedMotion ? STILL_SECONDS : 8)

  const fadeOut = LOOP_SECONDS - 3
  const opacity =
    seconds > fadeOut ? Math.max(0, (LOOP_SECONDS - 0.5 - seconds) / 2.5) : Math.min(1, seconds / 0.8)

  const cornProgress = Math.min(1, seconds / TRACTOR_SECONDS)
  const stopEnd = SPRAYER_STOP.at + SPRAYER_STOP.seconds
  const stopped = seconds >= SPRAYER_STOP.at && seconds < stopEnd
  const sprayerSeconds = stopped ? SPRAYER_STOP.at : seconds < stopEnd ? seconds : seconds - SPRAYER_STOP.seconds
  const soyProgress = Math.min(1, sprayerSeconds / SPRAYER_SECONDS)

  return (
    <>
      <svg
        viewBox={narrow ? '142 10 505 1100' : '142 -60 1600 889'}
        preserveAspectRatio="xMinYMin slice"
        aria-hidden="true"
        className="absolute inset-0 size-full"
      >
        <defs>
          <pattern id="furrows" width="9" height="9" patternUnits="userSpaceOnUse" patternTransform="rotate(6)">
            <path d="M0 0V9" stroke="#000" strokeOpacity=".16" strokeWidth="3" />
          </pattern>
          <clipPath id="corn-clip">
            <path d={CORN_PATH} />
          </clipPath>
          <clipPath id="soy-clip">
            <path d={SOY_PATH} />
          </clipPath>
        </defs>
        <Landscape />
        <WorkedField path={CORN_PATH} color="#6f8f3c" clip="corn-clip" route={CORN_ROUTE} progress={cornProgress} opacity={opacity} />
        <WorkedField path={SOY_PATH} color="#4f7d45" clip="soy-clip" route={SOY_ROUTE} progress={soyProgress} opacity={opacity} />
        <ProgressBar transform="translate(173 532) rotate(7.06)" width={460} label="Lote 1, maíz" progress={cornProgress} />
        <ProgressBar transform="translate(673 594) rotate(7.07)" width={420} label="Lote 2, soja" progress={soyProgress} />
        {!narrow && (
          <SceneMachine
            code="PULVERIZADORA-001"
            route={SOY_ROUTE}
            progress={soyProgress}
            status={soyProgress === 1 ? 'DETENIDA' : stopped ? 'RALENTI' : 'TRABAJANDO'}
            speed="15,4"
            opacity={opacity}
            narrow={narrow}
          />
        )}
        <SceneMachine
          code="TRACTOR-001"
          route={CORN_ROUTE}
          progress={cornProgress}
          status={cornProgress === 1 ? 'DETENIDA' : 'TRABAJANDO'}
          speed="8,2"
          alert={seconds >= 24 && seconds < 33 ? 'Motor a 109 °C' : undefined}
          opacity={opacity}
          narrow={narrow}
        />
      </svg>
      <div className="absolute top-4 left-4 z-10 flex flex-wrap items-center gap-x-3.5 gap-y-2 text-white">
        <button
          type="button"
          onClick={() => setPaused(running)}
          className="min-h-11 cursor-pointer rounded-md bg-foreground px-3.5 font-semibold"
        >
          {running ? 'Pausar' : 'Reproducir'}
        </button>
        <span className="rounded-md bg-foreground px-2.5 py-1 text-[15px]">Datos de ejemplo</span>
      </div>
    </>
  )
}

/** Segundos de la animación, que vuelve a empezar al terminar. */
function useClock(running: boolean, initialSeconds: number): number {
  const [seconds, setSeconds] = useState(initialSeconds)

  useEffect(() => {
    if (!running) return
    let previous: number | null = null
    let pending = 0
    let request = requestAnimationFrame(function tick(now) {
      // Con la pestaña oculta el navegador frena los cuadros: el tope evita un salto al volver.
      pending += previous === null ? 0 : Math.min(0.1, (now - previous) / 1000)
      previous = now
      if (pending >= FRAME_SECONDS) {
        const elapsed = pending
        pending = 0
        setSeconds((current) => (current + elapsed) % LOOP_SECONDS)
      }
      request = requestAnimationFrame(tick)
    })
    return () => cancelAnimationFrame(request)
  }, [running])

  return seconds
}

function Landscape() {
  return (
    <>
      <rect y="-400" width="2800" height="1700" fill="#2a3a2c" />
      <path d="M0 -400H215L150 540L0 520Z" fill="#33472f" />
      <path d="M0 550L150 566L110 1300H0Z" fill="#4a4a33" />
      <path d="M245 -400H715L686 60L215 20Z" fill="#40512f" />
      <path d="M755 -400H1190L1158 125L722 86Z" fill="#374a35" />
      <path d="M1230 -400H2800V400L1170 270Z" fill="#4c4c34" />
      <path d="M1165 310L2800 445V1300H1110Z" fill="#33482f" />
      <path d="M160 660L634 718L600 1300H110Z" fill="#3b4f33" />
      <path d="M668 722L1090 774L1060 1300H630Z" fill="#474a31" />
      <path d="M0 26L700 84L2800 276" fill="none" stroke="#b8ab8a" strokeWidth="9" />
      <path d="M694 84L614 1300" fill="none" stroke="#b8ab8a" strokeWidth="7" />
    </>
  )
}

interface WorkedFieldProps {
  path: string
  color: string
  clip: string
  route: FieldRoute
  progress: number
  opacity: number
}

function WorkedField({ path, color, clip, route, progress, opacity }: WorkedFieldProps) {
  return (
    <>
      <path d={path} fill={color} />
      <path
        d={routeProgress(route, progress).worked}
        clipPath={`url(#${clip})`}
        fill="none"
        stroke="var(--highlight)"
        strokeOpacity={0.62 * opacity}
        strokeWidth={route.passWidth + 1}
      />
      <path d={path} fill="url(#furrows)" stroke="#ffffff" strokeWidth="3" />
    </>
  )
}

interface ProgressBarProps {
  transform: string
  width: number
  label: string
  progress: number
}

function ProgressBar({ transform, width, label, progress }: ProgressBarProps) {
  return (
    <g transform={transform} fontSize="23" fill="#ffffff">
      <rect width={width} height="10" rx="5" fill="var(--foreground)" />
      <rect width={width * progress} height="10" rx="5" fill="var(--highlight)" />
      <text y="40" fontWeight="600">
        {label}
      </text>
      <text x={width} y="40" fontWeight="700" textAnchor="end">
        {progress === 1 ? 'Terminado' : `${Math.floor(progress * 100)} %`}
      </text>
    </g>
  )
}

interface SceneMachineProps {
  code: string
  route: FieldRoute
  progress: number
  status: OperationalStatus
  speed: string
  alert?: string
  opacity: number
  narrow: boolean
}

function SceneMachine({ code, route, progress, status, speed, alert, opacity, narrow }: SceneMachineProps) {
  const { x, y, boom } = routeProgress(route, progress)
  const { label, letter, color } = STATUS_INFO[status]
  const description = status === 'DETENIDA' ? label : `${label}, ${status === 'RALENTI' ? '0' : speed} km/h`
  // La etiqueta va hacia el centro del lote; en el celular, debajo de la máquina y sin salirse de la pantalla.
  const labelPosition = narrow
    ? `translate(${Math.max(150, Math.min(407, x - 116)) - x} 38)`
    : x > (route.minX + route.maxX) / 2
      ? 'translate(-272 -30)'
      : 'translate(40 -30)'

  return (
    <g opacity={opacity} fill="#ffffff">
      <path d={boom} stroke="#ffffff" strokeWidth="6" strokeLinecap="round" />
      <g transform={`translate(${x} ${y})`}>
        <circle r="22" fill={color} stroke="#ffffff" strokeWidth="4" />
        <circle r="30" fill="none" stroke={alert ? '#ef4444' : 'var(--highlight)'} strokeWidth="5" />
        <text y="8" fontSize="22" fontWeight="700" textAnchor="middle">
          {letter}
        </text>
        <g transform={labelPosition}>
          <rect width="232" height="60" rx="6" fill="var(--foreground)" />
          <text x="14" y="26" fontSize="20" fontWeight="700">
            {code}
          </text>
          <text x="14" y="49" fontSize="18" fill="#dbe4dc">
            {description}
          </text>
          {alert && (
            <>
              <rect y="66" width="232" height="36" rx="6" fill="var(--destructive)" />
              <text x="14" y="90" fontSize="18" fontWeight="700">
                {alert}
              </text>
            </>
          )}
        </g>
      </g>
    </g>
  )
}
