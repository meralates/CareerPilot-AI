import type { ApplicationStatus } from '@/api/types'
import { Badge, type BadgeProps } from '@/components/ui/badge'

const STATUS_VARIANTS: Record<ApplicationStatus, BadgeProps['variant']> = {
  SAVED: 'outline',
  APPLIED: 'default',
  ASSESSMENT: 'default',
  INTERVIEW: 'default',
  OFFER: 'success',
  REJECTED: 'destructive',
  WITHDRAWN: 'outline',
}

export function ApplicationStatusBadge({ status }: { status: ApplicationStatus }) {
  return <Badge variant={STATUS_VARIANTS[status]}>{status}</Badge>
}
