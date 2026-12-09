import { addDays, parseIsoDate } from '@/lib/istanbul'

/** Ayın görünür ızgarasının (Pazartesi başlangıçlı, 6 hafta) ilk ve son günü. */
export function gridRange(monthStart: string): { from: string; to: string } {
  const weekday = (parseIsoDate(monthStart).getUTCDay() + 6) % 7
  const from = addDays(monthStart, -weekday)
  return { from, to: addDays(from, 41) }
}
