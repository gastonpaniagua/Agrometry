import { Link } from 'react-router'

export function BackLink({ to, children }: { to: string; children: string }) {
  return (
    <Link to={to} className="w-fit py-1.5 font-semibold text-primary underline underline-offset-4">
      {children}
    </Link>
  )
}
