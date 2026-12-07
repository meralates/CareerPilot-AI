import { Sparkles } from 'lucide-react'

const STAT_TILES = [
  { label: 'Active applications', value: '—' },
  { label: 'Upcoming interviews', value: '—' },
  { label: 'Network follow-ups', value: '—' },
  { label: 'Learning goals in progress', value: '—' },
]

export default function DashboardPage() {
  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-foreground">Dashboard</h1>
        <p className="text-sm text-muted-foreground">
          Application stats, recent analyses, upcoming dates and learning priorities at a glance.
        </p>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {STAT_TILES.map((tile) => (
          <div key={tile.label} className="rounded-lg border border-border bg-card p-5">
            <p className="text-sm text-muted-foreground">{tile.label}</p>
            <p className="mt-2 text-2xl font-semibold text-foreground">{tile.value}</p>
          </div>
        ))}
      </div>

      <div className="flex items-start gap-3 rounded-lg border border-secondary bg-accent p-5 text-sm text-accent-foreground">
        <Sparkles className="mt-0.5 h-4 w-4 shrink-0" />
        <p>
          Live data will populate this dashboard once the profile, job and network modules land in
          Sprint 2.
        </p>
      </div>
    </div>
  )
}
