import { useCallback, useEffect, useState } from 'react'
import { ApiError } from './apiClient'

/** Liste verisi çeken sayfalar/sekmeler için ortak yükleniyor/hata/yeniden-yükle kalıbı. */
export function useAsyncList<T>(fetcher: () => Promise<T[]>, deps: unknown[] = []) {
  const [items, setItems] = useState<T[]>([])
  const [isLoading, setIsLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const reload = useCallback(() => {
    setIsLoading(true)
    setError(null)
    fetcher()
      .then(setItems)
      .catch((err) => setError(err instanceof ApiError ? err.message : 'Failed to load data.'))
      .finally(() => setIsLoading(false))
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps)

  useEffect(() => {
    reload()
  }, [reload])

  return { items, isLoading, error, reload, setItems }
}
