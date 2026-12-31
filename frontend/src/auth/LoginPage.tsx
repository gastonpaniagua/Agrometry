import { useMutation } from '@tanstack/react-query'
import type { FormEvent } from 'react'
import { Navigate, useLocation } from 'react-router'
import { apiFetch } from '@/api/client'
import type { TokenResponse } from '@/api/types'
import { Alert, AlertDescription } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { LoginScene } from './LoginScene'
import { startSession, useSession } from './session'

export function LoginPage() {
  const { token, expired } = useSession()
  const location = useLocation()
  const login = useMutation({
    mutationFn: (credentials: { email: string; password: string }) =>
      apiFetch<TokenResponse>('/auth/login', { method: 'POST', body: JSON.stringify(credentials) }),
    onSuccess: ({ accessToken }) => startSession(accessToken),
  })

  if (token) {
    const from = (location.state as { from?: string } | null)?.from
    return <Navigate to={from ?? '/'} replace />
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    login.mutate({ email: String(form.get('email')), password: String(form.get('password')) })
  }

  return (
    <main className="relative flex min-h-svh flex-wrap items-center justify-end overflow-hidden bg-land px-[clamp(16px,8vw,128px)] py-8">
      <LoginScene />
      {/* En el celular baja el formulario para que se vea el campo. */}
      <div aria-hidden="true" className="min-h-[330px] flex-[1_1_440px]" />
      <form
        className="relative flex min-w-0 flex-[0_1_400px] flex-col gap-5 rounded-lg bg-card p-8 shadow-[0_6px_24px_rgba(10,20,12,.35)]"
        onSubmit={handleSubmit}
      >
        <div className="flex flex-col gap-1.5">
          <p className="text-[22px] font-bold text-primary">Agrometry</p>
          <h1 className="text-3xl leading-tight font-bold">Ingresá para ver tu flota</h1>
        </div>
        {expired && !login.isError && (
          <Alert>
            <AlertDescription>Tu sesión venció. Volvé a ingresar.</AlertDescription>
          </Alert>
        )}
        {login.isError && (
          <Alert variant="destructive">
            <AlertDescription>{login.error.message}</AlertDescription>
          </Alert>
        )}
        <div className="grid gap-1.5">
          <Label htmlFor="email">Email</Label>
          <Input id="email" name="email" type="email" autoComplete="username" required autoFocus />
        </div>
        <div className="grid gap-1.5">
          <Label htmlFor="password">Contraseña</Label>
          <Input id="password" name="password" type="password" autoComplete="current-password" required />
        </div>
        <Button type="submit" size="lg" disabled={login.isPending}>
          {login.isPending ? 'Ingresando…' : 'Ingresar'}
        </Button>
      </form>
    </main>
  )
}
