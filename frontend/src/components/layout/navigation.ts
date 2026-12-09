import type { ComponentType } from 'react'
import {
  CalendarDays,
  FileText,
  Gauge,
  LineChart,
  Network,
  Settings,
  Sparkles,
  SquareUserRound,
  Target,
} from 'lucide-react'

export interface NavItem {
  label: string
  to: string
  icon: ComponentType<{ className?: string }>
}

export const NAV_ITEMS: NavItem[] = [
  { label: 'Dashboard', to: '/', icon: Gauge },
  { label: 'My Profile', to: '/profile', icon: SquareUserRound },
  { label: 'Job Management', to: '/jobs', icon: Target },
  { label: 'Network Hub', to: '/network', icon: Network },
  { label: 'Career Development', to: '/development', icon: Sparkles },
  { label: 'Career Calendar', to: '/calendar', icon: CalendarDays },
  { label: 'Insights', to: '/insights', icon: LineChart },
  { label: 'Career Reports', to: '/reports', icon: FileText },
  { label: 'Settings', to: '/settings', icon: Settings },
]
