import { apiFetch } from '@/lib/apiClient'

/** Basit liste/oluştur/güncelle/sil kalıbını paylaşan uç noktalar için ortak istemci. */
export function createCrudApi<TResponse, TInput>(basePath: string) {
  return {
    list: () => apiFetch<TResponse[]>(basePath),
    create: (input: TInput) =>
      apiFetch<TResponse>(basePath, { method: 'POST', body: JSON.stringify(input) }),
    update: (id: number, input: TInput) =>
      apiFetch<TResponse>(`${basePath}/${id}`, { method: 'PUT', body: JSON.stringify(input) }),
    remove: (id: number) => apiFetch<void>(`${basePath}/${id}`, { method: 'DELETE' }),
  }
}
