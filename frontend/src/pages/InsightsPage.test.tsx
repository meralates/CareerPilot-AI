import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { insightsApi } from '@/api/insights'
import type { InsightsData } from '@/api/types'
import InsightsPage from './InsightsPage'

vi.mock('@/api/insights', () => ({ insightsApi: { get: vi.fn() } }))
// jsdom'da ölçü olmadığı için ResponsiveContainer içeriği çizilmez; grafik iskeletini hafif bir kukla ile değiştiriyoruz.
vi.mock('@/features/insights/Charts', () => ({
  ChartCard: ({ title, children }: { title: string; children?: React.ReactNode }) => (
    <section aria-label={title}>
      <h2>{title}</h2>
      {children}
    </section>
  ),
  TimeSeriesChart: () => <div>time-series</div>,
  HorizontalBars: ({ label }: { label: string }) => <div>{label} chart</div>,
}))

const rate = (numerator: number, denominator: number, percentage: number | null) => ({
  numerator,
  denominator,
  percentage,
  smallSample: denominator >= 1 && denominator < 3,
  sufficientData: denominator >= 3,
})

const DATA: InsightsData = {
  metrics: {
    totalApplications: 10,
    activeApplications: 4,
    responseRate: rate(5, 10, 50),
    interviewRate: rate(2, 10, 20),
    offerCount: 1,
    rejectionCount: 3,
    averageResponseTime: { days: 6.5, sampleSize: 5, smallSample: false, sufficientData: true },
  },
  granularity: 'WEEK',
  applicationsOverTime: [{ start: '2027-01-04', count: 10 }],
  statusDistribution: [{ label: 'APPLIED', count: 10 }],
  sources: [{ label: 'LINKEDIN', count: 10 }],
  targetRoles: [{ label: 'Backend Engineer', count: 10 }],
  seniority: [],
  funnel: [
    { stage: 'Applied', count: 10, percentOfApplied: 100 },
    { stage: 'Assessment', count: 1, percentOfApplied: 10 },
    { stage: 'Interview', count: 2, percentOfApplied: 20 },
    { stage: 'Offer', count: 1, percentOfApplied: 10 },
  ],
  filterOptions: { targetRoles: ['Backend Engineer', 'Data Engineer'] },
  minSampleSize: 3,
}

describe('InsightsPage', () => {
  beforeEach(() => vi.resetAllMocks())

  it('renders metrics with numerator/denominator and conditional charts', async () => {
    vi.mocked(insightsApi.get).mockResolvedValue(DATA)
    render(<InsightsPage />)

    expect(await screen.findByText('50%')).toBeInTheDocument()
    expect(screen.getByText('5 of 10 applications')).toBeInTheDocument()
    expect(screen.getByText('20%')).toBeInTheDocument()
    expect(screen.getByText('6.5 days')).toBeInTheDocument()
    expect(screen.getByText('Application funnel')).toBeInTheDocument()
    // Seniority verisi yoksa grafik hiç gösterilmez
    expect(screen.queryByText('Applications by seniority')).not.toBeInTheDocument()
  })

  it('shows the real rate with numerator/denominator and a small-sample warning for 1-2 applications', async () => {
    vi.mocked(insightsApi.get).mockResolvedValue({
      ...DATA,
      metrics: {
        ...DATA.metrics,
        totalApplications: 2,
        responseRate: rate(1, 2, 50),
        interviewRate: rate(0, 2, 0),
        averageResponseTime: { days: 4, sampleSize: 1, smallSample: true, sufficientData: false },
      },
    })
    render(<InsightsPage />)

    expect(await screen.findByText('1 of 2 applications')).toBeInTheDocument()
    expect(screen.getByText('50%')).toBeInTheDocument()
    expect(screen.getByText('0 of 2 applications')).toBeInTheDocument()
    expect(screen.getByText('Based on 1 company response')).toBeInTheDocument()
    expect(screen.getAllByText('Small sample size')).toHaveLength(3)
    expect(screen.queryByText(/Not enough data yet/)).not.toBeInTheDocument()
  })

  it('shows "Not enough data yet" and no number when the denominator or sample is zero', async () => {
    vi.mocked(insightsApi.get).mockResolvedValue({
      ...DATA,
      metrics: {
        ...DATA.metrics,
        responseRate: rate(0, 0, null),
        interviewRate: rate(0, 0, null),
        averageResponseTime: { days: null, sampleSize: 0, smallSample: false, sufficientData: false },
      },
    })
    render(<InsightsPage />)

    expect(await screen.findAllByText(/Not enough data yet/)).toHaveLength(3)
    expect(screen.queryByText('Small sample size')).not.toBeInTheDocument()
    expect(screen.queryByText('NaN%')).not.toBeInTheDocument()
  })

  it('shows an empty state with zero applications', async () => {
    vi.mocked(insightsApi.get).mockResolvedValue({
      ...DATA,
      metrics: { ...DATA.metrics, totalApplications: 0, activeApplications: 0, responseRate: rate(0, 0, null), interviewRate: rate(0, 0, null) },
      applicationsOverTime: [],
    })
    render(<InsightsPage />)

    expect(await screen.findByText('No applications yet')).toBeInTheDocument()
    expect(screen.queryByText('Applications over time')).not.toBeInTheDocument()
  })

  it('sends filters to the backend and can reset them', async () => {
    vi.mocked(insightsApi.get).mockResolvedValue(DATA)
    render(<InsightsPage />)
    await screen.findByText('50%')

    const from = screen.getByLabelText('From')
    fireEvent.change(from, { target: { value: '2027-01-01' } })
    await waitFor(() => expect(insightsApi.get).toHaveBeenLastCalledWith({ from: '2027-01-01' }))

    fireEvent.click(screen.getByRole('button', { name: 'Reset filters' }))
    await waitFor(() => expect(insightsApi.get).toHaveBeenLastCalledWith({}))
  })

  it('shows an error with retry', async () => {
    vi.mocked(insightsApi.get).mockRejectedValueOnce(new Error('boom')).mockResolvedValue(DATA)
    render(<InsightsPage />)

    expect(await screen.findByRole('alert')).toHaveTextContent('Failed to load insights.')
    fireEvent.click(screen.getByRole('button', { name: 'Retry' }))
    expect(await screen.findByText('50%')).toBeInTheDocument()
  })
})
