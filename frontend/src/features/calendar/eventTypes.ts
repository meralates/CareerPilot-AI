import { BriefcaseBusiness, CalendarClock, GraduationCap, Network, Users, type LucideIcon } from 'lucide-react'
import type { CalendarEntry, CalendarEventType } from '@/api/types'

export interface EventTypeMeta {
  label: string
  icon: LucideIcon
  /** Token tabanlı sınıflar (ham renk yok): nokta ve etiket rengi. */
  dot: string
  chip: string
}

export const EVENT_TYPES: CalendarEventType[] = [
  'APPLICATION_DEADLINE',
  'INTERVIEW',
  'NETWORK_FOLLOW_UP',
  'LEARNING_DEADLINE',
  'PERSONAL',
]

export const EVENT_TYPE_META: Record<CalendarEventType, EventTypeMeta> = {
  APPLICATION_DEADLINE: { label: 'Application deadline', icon: BriefcaseBusiness, dot: 'bg-chart-5', chip: 'border-chart-5 text-chart-5' },
  INTERVIEW: { label: 'Interview', icon: Users, dot: 'bg-chart-1', chip: 'border-chart-1 text-chart-1' },
  NETWORK_FOLLOW_UP: { label: 'Network follow-up', icon: Network, dot: 'bg-chart-4', chip: 'border-chart-4 text-chart-4' },
  LEARNING_DEADLINE: { label: 'Learning deadline', icon: GraduationCap, dot: 'bg-chart-3', chip: 'border-chart-3 text-chart-3' },
  PERSONAL: { label: 'Personal event', icon: CalendarClock, dot: 'bg-muted-foreground', chip: 'border-muted-foreground text-muted-foreground' },
}

/** Kaynak kayda gidecek yol (yoksa null). */
export function entryHref(entry: CalendarEntry): string | null {
  if (!entry.link) return null
  switch (entry.link.type) {
    case 'JOB':
      return entry.link.id ? `/jobs/${entry.link.id}` : null
    case 'CONTACT':
      return entry.link.id ? `/network/${entry.link.id}` : null
    case 'LEARNING':
      return '/development'
  }
}
