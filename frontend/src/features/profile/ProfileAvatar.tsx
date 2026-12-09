import { useEffect, useState } from 'react'
import { profileApi } from '@/api/profile'

function initials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean)
  if (parts.length === 0) return '?'
  return (parts[0][0] + (parts.length > 1 ? parts[parts.length - 1][0] : '')).toUpperCase()
}

/** Profil fotoğrafı (yetkili endpoint'ten blob olarak alınır) ya da fotoğraf yokken baş harfli avatar. */
export default function ProfileAvatar({
  name,
  hasPhoto,
  version,
  className = 'h-24 w-24 text-2xl',
}: {
  name: string
  hasPhoto: boolean
  /** Fotoğraf değişince yeniden yüklemeyi tetikler. */
  version: string
  className?: string
}) {
  const [url, setUrl] = useState<string | null>(null)

  useEffect(() => {
    if (!hasPhoto) {
      setUrl(null)
      return
    }
    let objectUrl: string | null = null
    let cancelled = false
    profileApi
      .photo()
      .then((blob) => {
        if (cancelled) return
        objectUrl = URL.createObjectURL(blob)
        setUrl(objectUrl)
      })
      .catch(() => setUrl(null))
    return () => {
      cancelled = true
      if (objectUrl) URL.revokeObjectURL(objectUrl)
    }
  }, [hasPhoto, version])

  if (url) {
    return <img src={url} alt={`${name || 'Profile'} photo`} className={`${className} shrink-0 rounded-full object-cover`} />
  }
  return (
    <div
      aria-label="Profile avatar"
      className={`${className} flex shrink-0 items-center justify-center rounded-full bg-secondary font-semibold text-secondary-foreground`}
    >
      {initials(name)}
    </div>
  )
}
