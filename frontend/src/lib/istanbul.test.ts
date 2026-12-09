import { describe, expect, it } from 'vitest'
import { addDays, formatIsoDate, instantToIstanbulInput, istanbulDate, istanbulInputToInstant } from './istanbul'

describe('istanbul date helpers', () => {
  it('computes the Istanbul calendar day, not the UTC day', () => {
    // 21:30Z is already the next day in Istanbul (UTC+3)
    expect(istanbulDate(new Date('2027-03-31T21:30:00Z'))).toBe('2027-04-01')
    expect(istanbulDate(new Date('2027-12-31T20:59:00Z'))).toBe('2027-12-31')
    expect(istanbulDate(new Date('2027-12-31T21:00:00Z'))).toBe('2028-01-01')
  })

  it('converts datetime-local input to an instant and back without shifting the day', () => {
    const instant = istanbulInputToInstant('2027-04-01T00:30')
    expect(instant).toBe('2027-03-31T21:30:00.000Z')
    expect(instantToIstanbulInput(instant)).toBe('2027-04-01T00:30')
  })

  it('adds days across month and year boundaries', () => {
    expect(addDays('2027-12-31', 1)).toBe('2028-01-01')
    expect(addDays('2028-03-01', -1)).toBe('2028-02-29') // leap year
    expect(addDays('2027-01-31', 1)).toBe('2027-02-01')
  })

  it('formats plain ISO dates without timezone drift', () => {
    expect(formatIsoDate('2027-01-01', { day: 'numeric', month: 'short' })).toBe('1 Jan')
  })
})
