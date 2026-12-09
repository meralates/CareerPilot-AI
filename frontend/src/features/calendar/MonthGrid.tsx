import type { CalendarEntry } from '@/api/types'
import { addDays } from '@/lib/istanbul'
import { cn } from '@/lib/utils'
import { EVENT_TYPE_META } from './eventTypes'
import { gridRange } from './gridRange'

const WEEKDAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']

interface MonthGridProps {
  monthStart: string // YYYY-MM-01
  entriesByDate: Map<string, CalendarEntry[]>
  selected: string
  today: string
  onSelect: (date: string) => void
}

export function MonthGrid({ monthStart, entriesByDate, selected, today, onSelect }: MonthGridProps) {
  const { from } = gridRange(monthStart)
  const month = monthStart.slice(0, 7)
  const days = Array.from({ length: 42 }, (_, i) => addDays(from, i))

  return (
    <div role="grid" aria-label="Calendar month" className="overflow-hidden rounded-lg border border-border bg-card">
      <div role="row" className="grid grid-cols-7 border-b border-border bg-muted/50 text-center text-xs font-medium text-muted-foreground">
        {WEEKDAYS.map((d) => (
          <div key={d} role="columnheader" className="py-2">
            {d}
          </div>
        ))}
      </div>
      <div className="grid grid-cols-7">
        {days.map((day) => {
          const entries = entriesByDate.get(day) ?? []
          const inMonth = day.startsWith(month)
          const types = Array.from(new Set(entries.map((e) => e.type)))
          return (
            <button
              key={day}
              type="button"
              role="gridcell"
              aria-selected={day === selected}
              aria-label={`${day}${entries.length ? `, ${entries.length} event${entries.length === 1 ? '' : 's'}` : ''}`}
              onClick={() => onSelect(day)}
              className={cn(
                'flex h-16 flex-col items-start gap-1 border-b border-r border-border p-1.5 text-left text-sm transition-colors hover:bg-muted/60 sm:h-20 sm:p-2',
                !inMonth && 'bg-muted/30 text-muted-foreground',
                day === selected && 'bg-secondary hover:bg-secondary',
              )}
            >
              <span
                className={cn(
                  'flex h-6 w-6 items-center justify-center rounded-full text-xs',
                  day === today && 'bg-primary font-semibold text-primary-foreground',
                )}
              >
                {Number(day.slice(8))}
              </span>
              {entries.length > 0 && (
                <span className="flex flex-wrap items-center gap-1">
                  {types.map((type) => (
                    <span key={type} className={cn('h-2 w-2 rounded-full', EVENT_TYPE_META[type].dot)} />
                  ))}
                  {entries.length > 1 && <span className="text-[10px] text-muted-foreground">{entries.length}</span>}
                </span>
              )}
            </button>
          )
        })}
      </div>
    </div>
  )
}
