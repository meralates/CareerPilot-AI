import type { ReactNode } from 'react'
import { Bar, BarChart, CartesianGrid, Cell, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { formatIsoDate } from '@/lib/istanbul'

/** Renkler yalnızca tasarım token'larından (CSS değişkenleri) gelir. */
const TICK = { fill: 'var(--color-muted-foreground)', fontSize: 12 }
const PALETTE = ['var(--color-chart-1)', 'var(--color-chart-2)', 'var(--color-chart-3)', 'var(--color-chart-4)', 'var(--color-chart-5)']
const TOOLTIP_STYLE = {
  background: 'var(--color-card)',
  border: '1px solid var(--color-border)',
  borderRadius: 8,
  fontSize: 12,
}

export function ChartCard({ title, note, empty, children }: { title: string; note?: string; empty?: string; children?: ReactNode }) {
  return (
    <section className="rounded-lg border border-border bg-card p-5">
      <h2 className="text-sm font-semibold text-foreground">{title}</h2>
      {note && <p className="mt-0.5 text-xs text-muted-foreground">{note}</p>}
      <div className="mt-3">{empty ? <p className="py-10 text-center text-sm text-muted-foreground">{empty}</p> : children}</div>
    </section>
  )
}

export function TimeSeriesChart({ data, granularity }: { data: { start: string; count: number }[]; granularity: 'WEEK' | 'MONTH' }) {
  const rows = data.map((d) => ({
    ...d,
    label: granularity === 'MONTH' ? formatIsoDate(d.start, { month: 'short', year: '2-digit' }) : formatIsoDate(d.start, { day: 'numeric', month: 'short' }),
  }))
  return (
    <div role="img" aria-label={`Applications per ${granularity === 'WEEK' ? 'week' : 'month'}`} className="h-60">
      <ResponsiveContainer width="100%" height="100%">
        <BarChart data={rows} margin={{ left: -20, right: 8, top: 8 }}>
          <CartesianGrid vertical={false} stroke="var(--color-border)" />
          <XAxis dataKey="label" tick={TICK} tickLine={false} axisLine={false} />
          <YAxis allowDecimals={false} tick={TICK} tickLine={false} axisLine={false} />
          <Tooltip contentStyle={TOOLTIP_STYLE} cursor={{ fill: 'var(--color-muted)' }} />
          <Bar dataKey="count" name="Applications" fill="var(--color-chart-1)" radius={[4, 4, 0, 0]} />
        </BarChart>
      </ResponsiveContainer>
    </div>
  )
}

/** Yatay çubuk grafik: kategori etiketleri uzun olabildiği için dikey eksende gösterilir. */
export function HorizontalBars({ data, label }: { data: { label: string; count: number }[]; label: string }) {
  const height = Math.max(160, data.length * 36 + 20)
  return (
    <div role="img" aria-label={label} style={{ height }}>
      <ResponsiveContainer width="100%" height="100%">
        <BarChart data={data} layout="vertical" margin={{ left: 8, right: 16 }}>
          <CartesianGrid horizontal={false} stroke="var(--color-border)" />
          <XAxis type="number" allowDecimals={false} tick={TICK} tickLine={false} axisLine={false} />
          <YAxis type="category" dataKey="label" width={110} tick={TICK} tickLine={false} axisLine={false} />
          <Tooltip contentStyle={TOOLTIP_STYLE} cursor={{ fill: 'var(--color-muted)' }} />
          <Bar dataKey="count" name="Applications" radius={[0, 4, 4, 0]}>
            {data.map((_, i) => (
              <Cell key={i} fill={PALETTE[i % PALETTE.length]} />
            ))}
          </Bar>
        </BarChart>
      </ResponsiveContainer>
    </div>
  )
}
