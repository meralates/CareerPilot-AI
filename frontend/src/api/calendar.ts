import { apiFetch } from '@/lib/apiClient'
import type { CalendarEntry, CalendarEventDetail, CalendarEventInput } from './types'

export const calendarApi = {
  entries: (from: string, to: string) =>
    apiFetch<CalendarEntry[]>(`/api/calendar?from=${from}&to=${to}`),
  upcoming: (limit = 8) => apiFetch<CalendarEntry[]>(`/api/calendar/upcoming?limit=${limit}`),
  getEvent: (id: number) => apiFetch<CalendarEventDetail>(`/api/calendar/events/${id}`),
  createEvent: (input: CalendarEventInput) =>
    apiFetch<CalendarEventDetail>('/api/calendar/events', { method: 'POST', body: JSON.stringify(input) }),
  updateEvent: (id: number, input: CalendarEventInput) =>
    apiFetch<CalendarEventDetail>(`/api/calendar/events/${id}`, { method: 'PUT', body: JSON.stringify(input) }),
  removeEvent: (id: number) => apiFetch<void>(`/api/calendar/events/${id}`, { method: 'DELETE' }),
}
