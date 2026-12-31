import type { ComponentProps } from 'react'
import { Link } from 'react-router'
import { buttonVariants } from '@/components/ui/button'
import { cn } from '@/lib/utils'

interface Props extends ComponentProps<typeof Link> {
  variant?: 'default' | 'outline'
}

export function ButtonLink({ variant, className, ...props }: Props) {
  return <Link className={cn(buttonVariants({ variant }), className)} {...props} />
}
