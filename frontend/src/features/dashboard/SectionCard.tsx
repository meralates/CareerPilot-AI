import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'

interface SectionCardProps {
  title: string
  to?: string
  linkLabel?: string
  empty?: string
  emptyAction?: { label: string; to: string }
  isEmpty?: boolean
  children?: ReactNode
}

/** Dashboard bölümleri için ortak kart: başlık + ilgili sayfaya bağlantı + boş durum. */
export function SectionCard({ title, to, linkLabel = 'View all', empty, emptyAction, isEmpty, children }: SectionCardProps) {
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
      {isEmpty ? (
        <div className="space-y-2">
          <p className="text-sm text-muted-foreground">{empty}</p>
          {emptyAction && (
            <Link to={emptyAction.to} className="inline-block text-sm font-medium text-primary hover:underline">
              {emptyAction.label}
            </Link>
          )}
        </div>
      ) : (
        children
      )}
    </section>
  )
}
