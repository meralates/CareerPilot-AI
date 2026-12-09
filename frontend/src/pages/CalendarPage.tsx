import { AlertCircle, ChevronLeft, ChevronRight, ExternalLink, Pencil, Plus, Trash2 } from 'lucide-react'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { calendarApi } from '@/api/calendar'
import type { CalendarEntry, CalendarEventDetail, CalendarEventInput, CalendarEventType } from '@/api/types'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { ConfirmDialog } from '@/components/ui/confirm-dialog'
import { LoadingState } from '@/components/ui/spinner'
import { useToast } from '@/components/ui/toast'
import { EventFormDialog } from '@/features/calendar/EventFormDialog'
import { EVENT_TYPES, EVENT_TYPE_META, entryHref } from '@/features/calendar/eventTypes'
import { gridRange } from '@/features/calendar/gridRange'
import { MonthGrid } from '@/features/calendar/MonthGrid'
import { ApiError } from '@/lib/apiClient'
import { formatIsoDate, istanbulDate, parseIsoDate, toIsoDate } from '@/lib/istanbul'
import { cn } from '@/lib/utils'

function shiftMonth(monthStart: string, delta: number): string {
  const date = parseIsoDate(monthStart)
  date.setUTCMonth(date.getUTCMonth() + delta, 1)
  return toIsoDate(date)
}

function EntryRow({
  entry,
  showDate,
  onEdit,
  onDelete,
}: {
  entry: CalendarEntry
  showDate?: boolean
  onEdit: (entry: CalendarEntry) => void
  onDelete: (entry: CalendarEntry) => void
}) {
  const meta = EVENT_TYPE_META[entry.type]
  const Icon = meta.icon
  const href = entryHref(entry)
  return (
    <li className="flex items-start gap-3 py-3">
      <span className={cn('mt-1.5 h-2.5 w-2.5 shrink-0 rounded-full', meta.dot)} aria-hidden />
      <div className="min-w-0 flex-1">
        <p className={cn('text-sm font-medium text-foreground', entry.completed && 'text-muted-foreground line-through')}>
          {entry.title}
        </p>
        <p className="mt-0.5 flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-muted-foreground">
          <span className="inline-flex items-center gap-1">
            <Icon className="h-3 w-3" />
            {meta.label}
          </span>
          {showDate && <span>{formatIsoDate(entry.date)}</span>}
          {entry.time && <span>{entry.time.slice(0, 5)}</span>}
          {entry.source === 'AUTOMATIC' && <Badge variant="outline">Auto</Badge>}
          {entry.completed && <Badge variant="success">Done</Badge>}
        </p>
        {entry.description && <p className="mt-1 text-xs text-muted-foreground">{entry.description}</p>}
        {href && (
          <Link to={href} className="mt-1 inline-flex items-center gap-1 text-xs font-medium text-primary hover:underline">
            <ExternalLink className="h-3 w-3" />
            {entry.link?.label ?? 'Open'}
          </Link>
        )}
      </div>
      {entry.source === 'MANUAL' && (
        <div className="flex shrink-0 gap-1">
          <Button variant="ghost" size="sm" aria-label={`Edit ${entry.title}`} onClick={() => onEdit(entry)}>
            <Pencil className="h-4 w-4" />
          </Button>
          <Button variant="ghost" size="sm" aria-label={`Delete ${entry.title}`} onClick={() => onDelete(entry)}>
            <Trash2 className="h-4 w-4" />
          </Button>
        </div>
      )}
    </li>
  )
}

export default function CalendarPage() {
  const { showSuccess, showError } = useToast()
  const today = istanbulDate()
  const [monthStart, setMonthStart] = useState(`${today.slice(0, 7)}-01`)
  const [selected, setSelected] = useState(today)
  const [entries, setEntries] = useState<CalendarEntry[]>([])
  const [upcoming, setUpcoming] = useState<CalendarEntry[]>([])
  const [activeTypes, setActiveTypes] = useState<Set<CalendarEventType>>(new Set(EVENT_TYPES))
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [formOpen, setFormOpen] = useState(false)
  const [editing, setEditing] = useState<CalendarEventDetail | null>(null)
  const [deleting, setDeleting] = useState<CalendarEntry | null>(null)

  const load = useCallback(() => {
    const { from, to } = gridRange(monthStart)
    setIsLoading(true)
    setError(null)
    Promise.all([calendarApi.entries(from, to), calendarApi.upcoming(8)])
      .then(([monthEntries, upcomingEntries]) => {
        setEntries(monthEntries)
        setUpcoming(upcomingEntries)
      })
      .catch((err) => setError(err instanceof ApiError ? err.message : 'Failed to load the calendar.'))
      .finally(() => setIsLoading(false))
  }, [monthStart])

  useEffect(() => {
    load()
  }, [load])

  const visibleEntries = useMemo(() => entries.filter((e) => activeTypes.has(e.type)), [entries, activeTypes])
  const entriesByDate = useMemo(() => {
    const map = new Map<string, CalendarEntry[]>()
    for (const entry of visibleEntries) {
      map.set(entry.date, [...(map.get(entry.date) ?? []), entry])
    }
    return map
  }, [visibleEntries])
  const visibleUpcoming = upcoming.filter((e) => activeTypes.has(e.type))
  const selectedEntries = entriesByDate.get(selected) ?? []

  function toggleType(type: CalendarEventType) {
    setActiveTypes((current) => {
      const next = new Set(current)
      if (next.has(type)) next.delete(type)
      else next.add(type)
      return next
    })
  }

  function goToToday() {
    setMonthStart(`${today.slice(0, 7)}-01`)
    setSelected(today)
  }

  async function openEdit(entry: CalendarEntry) {
    if (entry.manualEventId === null) return
    try {
      setEditing(await calendarApi.getEvent(entry.manualEventId))
      setFormOpen(true)
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not load this event.')
    }
  }

  function openCreate() {
    setEditing(null)
    setFormOpen(true)
  }

  async function handleSubmit(input: CalendarEventInput) {
    if (editing) {
      await calendarApi.updateEvent(editing.id, input)
      showSuccess('Event updated.')
    } else {
      await calendarApi.createEvent(input)
      showSuccess('Event added.')
    }
    load()
  }

  async function handleDelete() {
    if (!deleting || deleting.manualEventId === null) return
    try {
      await calendarApi.removeEvent(deleting.manualEventId)
      showSuccess('Event deleted.')
      load()
    } catch (err) {
      showError(err instanceof ApiError ? err.message : 'Could not delete this event.')
    } finally {
      setDeleting(null)
    }
  }

  const monthLabel = new Intl.DateTimeFormat('en-GB', { month: 'long', year: 'numeric', timeZone: 'UTC' }).format(
    parseIsoDate(monthStart),
  )

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h1 className="text-2xl font-semibold text-foreground">Career Calendar</h1>
          <p className="text-sm text-muted-foreground">
            Deadlines, interviews, follow-ups and learning goals from your records, plus your own events. Times are Istanbul time.
          </p>
        </div>
        <Button onClick={openCreate}>
          <Plus className="h-4 w-4" />
          Add event
        </Button>
      </div>

      <div className="flex flex-wrap gap-2" role="group" aria-label="Event type filters">
        {EVENT_TYPES.map((type) => {
          const meta = EVENT_TYPE_META[type]
          const active = activeTypes.has(type)
          return (
            <button
              key={type}
              type="button"
              aria-pressed={active}
              onClick={() => toggleType(type)}
              className={cn(
                'inline-flex items-center gap-2 rounded-full border px-3 py-1 text-xs font-medium transition-colors',
                active ? 'border-border bg-card text-foreground' : 'border-dashed border-border bg-transparent text-muted-foreground',
              )}
            >
              <span className={cn('h-2 w-2 rounded-full', active ? meta.dot : 'bg-border')} />
              {meta.label}
            </button>
          )
        })}
      </div>

      {error && (
        <div role="alert" className="flex items-center gap-2 rounded-lg border border-destructive/30 bg-destructive/5 p-4 text-sm text-destructive">
          <AlertCircle className="h-4 w-4" />
          {error}
          <Button variant="outline" size="sm" className="ml-auto" onClick={load}>
            Retry
          </Button>
        </div>
      )}

      <div className="grid grid-cols-1 gap-5 lg:grid-cols-[minmax(0,1fr)_20rem]">
        <div className="space-y-3">
          <div className="flex items-center justify-between gap-2">
            <h2 className="text-lg font-semibold text-foreground" aria-live="polite">
              {monthLabel}
            </h2>
            <div className="flex items-center gap-1">
              <Button variant="outline" size="sm" aria-label="Previous month" onClick={() => setMonthStart(shiftMonth(monthStart, -1))}>
                <ChevronLeft className="h-4 w-4" />
              </Button>
              <Button variant="outline" size="sm" onClick={goToToday}>
                Today
              </Button>
              <Button variant="outline" size="sm" aria-label="Next month" onClick={() => setMonthStart(shiftMonth(monthStart, 1))}>
                <ChevronRight className="h-4 w-4" />
              </Button>
            </div>
          </div>
          {isLoading && entries.length === 0 ? (
            <LoadingState label="Loading calendar…" />
          ) : (
            <MonthGrid monthStart={monthStart} entriesByDate={entriesByDate} selected={selected} today={today} onSelect={setSelected} />
          )}
        </div>

        <aside className="space-y-4">
          <section className="rounded-lg border border-border bg-card p-4">
            <h2 className="text-sm font-semibold text-foreground">{formatIsoDate(selected, { dateStyle: 'full' })}</h2>
            {selectedEntries.length === 0 ? (
              <p className="mt-2 text-sm text-muted-foreground">Nothing scheduled for this day.</p>
            ) : (
              <ul className="divide-y divide-border">
                {selectedEntries.map((entry) => (
                  <EntryRow key={entry.id} entry={entry} onEdit={openEdit} onDelete={setDeleting} />
                ))}
              </ul>
            )}
          </section>

          <section className="rounded-lg border border-border bg-card p-4">
            <h2 className="text-sm font-semibold text-foreground">Upcoming</h2>
            {visibleUpcoming.length === 0 ? (
              <p className="mt-2 text-sm text-muted-foreground">No upcoming events in the next 60 days.</p>
            ) : (
              <ul className="divide-y divide-border">
                {visibleUpcoming.map((entry) => (
                  <EntryRow key={entry.id} entry={entry} showDate onEdit={openEdit} onDelete={setDeleting} />
                ))}
              </ul>
            )}
          </section>
        </aside>
      </div>

      <EventFormDialog open={formOpen} onOpenChange={setFormOpen} event={editing} defaultDate={selected} onSubmit={handleSubmit} />
      <ConfirmDialog
        open={deleting !== null}
        onOpenChange={(open) => !open && setDeleting(null)}
        title="Delete this event?"
        description={`"${deleting?.title ?? ''}" will be removed from your calendar.`}
        onConfirm={handleDelete}
      />
    </div>
  )
}
