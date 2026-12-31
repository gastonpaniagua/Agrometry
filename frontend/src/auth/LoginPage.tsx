import { useMutation } from '@tanstack/react-query'
import { Sprout } from 'lucide-react'
import type { FormEvent } from 'react'
import { Navigate, useLocation } from 'react-router'
import { apiFetch } from '@/api/client'
import type { TokenResponse } from '@/api/types'
import { Alert, AlertDescription } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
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
    <main className="flex min-h-svh items-center justify-center bg-muted p-4">
      <Card className="w-full max-w-sm">
        <CardHeader>
          <Sprout className="mb-2 size-8 text-primary" aria-hidden="true" />
          <CardTitle>
            <h1 className="text-xl">Agrometry</h1>
          </CardTitle>
          <CardDescription>Ingresá para ver tu flota</CardDescription>
        </CardHeader>
        <CardContent>
          <form className="grid gap-4" onSubmit={handleSubmit}>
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
            <div className="grid gap-2">
              <Label htmlFor="email">Email</Label>
              <Input id="email" name="email" type="email" autoComplete="username" required autoFocus />
            </div>
            <div className="grid gap-2">
              <Label htmlFor="password">Contraseña</Label>
              <Input id="password" name="password" type="password" autoComplete="current-password" required />
            </div>
            <Button type="submit" size="lg" disabled={login.isPending}>
              {login.isPending ? 'Ingresando…' : 'Ingresar'}
            </Button>
          </form>
        </CardContent>
      </Card>
    </main>
  )
}
