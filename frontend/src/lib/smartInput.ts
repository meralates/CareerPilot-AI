/** Smart input for the Dashboard analyzer: one field that accepts a job link or the pasted description. */

export const LINKEDIN_MESSAGE =
  'LinkedIn restricts automated access to job postings. Please paste the job description below to continue.'

export type InputKind = 'empty' | 'url' | 'text'

const SINGLE_URL = /^(?:https?:\/\/|www\.)\S+$/i

export function detectInput(value: string): InputKind {
  const trimmed = value.trim()
  if (trimmed === '') return 'empty'
  return SINGLE_URL.test(trimmed) ? 'url' : 'text'
}

export function isLinkedInUrl(value: string): boolean {
  const trimmed = value.trim()
  if (!SINGLE_URL.test(trimmed)) return false
  try {
    const host = new URL(/^www\./i.test(trimmed) ? `https://${trimmed}` : trimmed).hostname.toLowerCase()
    return host === 'linkedin.com' || host.endsWith('.linkedin.com')
  } catch {
    return /linkedin\.com/i.test(trimmed)
  }
}
