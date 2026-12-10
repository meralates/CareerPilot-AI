import { ChevronDown } from 'lucide-react'
import { useId, useState, type ReactNode } from 'react'

/** Expandable card used for the detailed (secondary) parts of an analysis. Collapsed by default. */
export function CollapsibleSection({
  title,
  hint,
  icon,
  defaultOpen = false,
  children,
}: {
  title: string
  hint?: string
  icon?: ReactNode
  defaultOpen?: boolean
  children: ReactNode
}) {
  const [open, setOpen] = useState(defaultOpen)
  const panelId = useId()
  return (
    <section className="rounded-lg border border-border bg-card">
      <h3>
        <button
          type="button"
          aria-expanded={open}
          aria-controls={panelId}
          onClick={() => setOpen((o) => !o)}
          className="flex w-full items-center justify-between gap-3 px-4 py-3 text-left"
        >
          <span className="flex min-w-0 items-center gap-2 text-sm font-semibold text-foreground">
            {icon}
            {title}
            {hint && <span className="truncate text-xs font-normal text-muted-foreground">{hint}</span>}
          </span>
          <ChevronDown className={`h-4 w-4 shrink-0 text-muted-foreground transition-transform ${open ? 'rotate-180' : ''}`} />
        </button>
      </h3>
      {open && (
        <div id={panelId} className="space-y-3 border-t border-border px-4 py-4">
          {children}
        </div>
      )}
    </section>
  )
}
