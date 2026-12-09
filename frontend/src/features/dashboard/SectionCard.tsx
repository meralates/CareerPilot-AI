import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'

interface SectionCardProps {
  title: string
  to?: string
  linkLabel?: string
  empty?: string
  isEmpty?: boolean
  children?: ReactNode
}

/** Dashboard bölümleri için ortak kart: başlık + ilgili sayfaya bağlantı + boş durum. */
export function SectionCard({ title, to, linkLabel = 'View all', empty, isEmpty, children }: SectionCardProps) {
  return (
    <section className="rounded-lg border border-border bg-card p-5">
      <div className="mb-3 flex items-center justify-between gap-2">
        <h2 className="text-sm font-semibold text-foreground">{title}</h2>
        {to && (
          <Link to={to} className="text-xs font-medium text-primary hover:underline">
            {linkLabel}
          </Link>
        )}
      </div>
      {isEmpty ? <p className="text-sm text-muted-foreground">{empty}</p> : children}
    </section>
  )
}
