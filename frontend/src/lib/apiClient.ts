const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'
const TOKEN_STORAGE_KEY = 'careerpilot_token'
export const UNAUTHORIZED_EVENT = 'careerpilot:unauthorized'

export function getStoredToken(): string | null {
  return localStorage.getItem(TOKEN_STORAGE_KEY)
}

export function setStoredToken(token: string): void {
  localStorage.setItem(TOKEN_STORAGE_KEY, token)
}

export function clearStoredToken(): void {
  localStorage.removeItem(TOKEN_STORAGE_KEY)
}

export class ApiError extends Error {
  status: number

  constructor(status: number, message: string) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

function buildHeaders(body: unknown): Headers {
  const headers = new Headers()
  // FormData (dosya yükleme) için Content-Type'ı tarayıcı kendi sınır (boundary) değeriyle
  // otomatik ayarlamalıdır — burada elle JSON'a zorlamak isteği bozar.
  if (!(body instanceof FormData)) {
    headers.set('Content-Type', 'application/json')
  }
  const token = getStoredToken()
  if (token) {
    headers.set('Authorization', `Bearer ${token}`)
  }
  return headers
}

async function handleErrorResponse(response: Response): Promise<never> {
  if (response.status === 401) {
    clearStoredToken()
    // AuthProvider'a haber ver: aksi halde oturum düşmesine rağmen arayüz "giriş yapılmış" kalır.
    window.dispatchEvent(new Event(UNAUTHORIZED_EVENT))
    throw new ApiError(401, 'Your session has expired. Please sign in again.')
  }
  const body = await response.json().catch(() => null)
  throw new ApiError(response.status, body?.message ?? 'An unexpected error occurred.')
}

export async function apiFetch<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = buildHeaders(init.body)
  const response = await fetch(`${API_BASE_URL}${path}`, { ...init, headers })

  if (!response.ok) {
    await handleErrorResponse(response)
  }

  if (response.status === 204) {
    return undefined as T
  }

  return (await response.json()) as T
}

/** Dosya indirme/görüntüleme için — ör. CV PDF'i. */
export async function apiFetchBlob(path: string, init: RequestInit = {}): Promise<Blob> {
  const headers = buildHeaders(init.body)
  const response = await fetch(`${API_BASE_URL}${path}`, { ...init, headers })

  if (!response.ok) {
    await handleErrorResponse(response);
  }

  return response.blob()
}

/** Yetkilendirmeli düz metin indirme (ör. örnek içe aktarma dosyası): sonucu tarayıcı dosyası olarak kaydeder. */
export async function downloadAuthenticated(path: string, filename: string): Promise<void> {
  const response = await fetch(`${API_BASE_URL}${path}`, { headers: buildHeaders(undefined) })
  if (!response.ok) {
    await handleErrorResponse(response)
  }
  const blob = await response.blob()
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  link.click()
  URL.revokeObjectURL(url)
}
