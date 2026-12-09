/**
 * Uygulamanın gün/saat sınırı Europe/Istanbul'dur (backend ile aynı). Türkiye 2016'dan beri sabit UTC+3
 * kullanır (yaz saati yok); yine de gösterim/"bugün" hesabı tarayıcı saat dilimine değil Intl'e
 * ve açık dilime dayanır, böylece gün kayması oluşmaz.
 */
export const APP_TIME_ZONE = 'Europe/Istanbul'
const ISTANBUL_OFFSET = '+03:00'

const dateFormatter = new Intl.DateTimeFormat('en-CA', {
  timeZone: APP_TIME_ZONE,
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
})

/** Verilen anın İstanbul takvimindeki günü (YYYY-MM-DD). */
export function istanbulDate(date: Date = new Date()): string {
  return dateFormatter.format(date)
}

/** `datetime-local` girdisini (İstanbul duvar saati) ISO instant'a çevirir. */
export function istanbulInputToInstant(value: string): string {
  return new Date(`${value}:00${ISTANBUL_OFFSET}`).toISOString()
}

/** ISO instant → `datetime-local` girdi değeri (İstanbul duvar saati). */
export function instantToIstanbulInput(iso: string): string {
  const parts = new Intl.DateTimeFormat('sv-SE', {
    timeZone: APP_TIME_ZONE,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hourCycle: 'h23',
  }).format(new Date(iso))
  return parts.replace(' ', 'T')
}

export function formatInstantIstanbul(iso: string): string {
  try {
    return new Intl.DateTimeFormat('en-GB', {
      timeZone: APP_TIME_ZONE,
      dateStyle: 'medium',
      timeStyle: 'short',
    }).format(new Date(iso))
  } catch {
    return String(iso ?? '')
  }
}

/** YYYY-MM-DD metnini saat dilimi kayması olmadan yerel (UTC) tarih nesnesine çevirir. */
export function parseIsoDate(value: string): Date {
  return new Date(`${value}T00:00:00Z`)
}

export function formatIsoDate(value: string, options: Intl.DateTimeFormatOptions = { dateStyle: 'medium' }): string {
  // Intl.format geçersiz tarihte RangeError fırlatır; render sırasında fırlarsa tüm sayfa çöker
  // (beyaz ekran). Geçersiz/eksik değerde ham değeri göster.
  try {
    return new Intl.DateTimeFormat('en-GB', { ...options, timeZone: 'UTC' }).format(parseIsoDate(value))
  } catch {
    return String(value ?? '')
  }
}

export function toIsoDate(date: Date): string {
  return date.toISOString().slice(0, 10)
}

export function addDays(value: string, days: number): string {
  const date = parseIsoDate(value)
  date.setUTCDate(date.getUTCDate() + days)
  return toIsoDate(date)
}
