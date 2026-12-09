import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { useState } from 'react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { intelligenceApi } from '@/api/intelligence'
import { opportunitiesApi } from '@/api/opportunities'
import type { CareerRecommendations, Opportunity } from '@/api/types'
import { ApiError } from '@/lib/apiClient'
import { CareerRecommendations as RecommendationsCard } from './CareerRecommendations'
import { JobAnalyzer } from './JobAnalyzer'

vi.mock('@/api/opportunities', () => ({ opportunitiesApi: { analyze: vi.fn(), get: vi.fn(), save: vi.fn(), track: vi.fn() } }))
vi.mock('@/api/intelligence', () => ({ intelligenceApi: { recommendations: vi.fn(), addLearningGoal: vi.fn() } }))
vi.mock('@/api/roadmaps', () => ({ roadmapsApi: { createManual: vi.fn() } }))

const OPPORTUNITY: Opportunity = {
  job: { id: 11, company: 'Acme Technologies', position: 'Backend Engineer (.NET)', seniority: 'Mid', location: 'Istanbul', workMode: 'HYBRID', url: null, deadline: null },
  saved: false,
  tracked: false,
  compatibility: {
    id: 1, jobPostingId: 11, resumeId: 1, status: 'SUCCESS', modelUsed: 'test-model', promptVersion: 'v1', technicalScore: 80, coverageRate: 100,
    experienceEligibility: null, educationEligibility: null, languageEligibility: null, outdated: false, errorMessage: null,
    inputTokens: 10, outputTokens: 10, createdAt: '2027-01-01T00:00:00Z', disclaimer: 'Not a hiring probability.',
    requirements: [
      { id: 1, category: 'SKILL', name: 'C#', description: 'C# required', importance: 'MANDATORY', minimumLevel: null, matchStatus: 'MET', sourceEvidence: 'C# required', userEvidence: 'ASP.NET Core APIs', weight: 2 },
      { id: 2, category: 'SKILL', name: 'RabbitMQ', description: 'Messaging', importance: 'PREFERRED', minimumLevel: null, matchStatus: 'MISSING', sourceEvidence: 'RabbitMQ plus', userEvidence: null, weight: 1 },
    ],
  },
  assessment: 'Your Java-centred CV undersells your .NET experience.',
  cvStrategy: {
    currentCvFocus: 'Java and Spring Boot centred', targetFocus: '.NET centred', needsTailoredCv: true,
    recommendation: 'Prepare a .NET-focused version of your CV.',
    experiencesToHighlight: [{ title: 'ASP.NET Core APIs', reason: 'Core stack', evidence: 'built ASP.NET Core APIs' }],
    professionalSummary: null,
    technicalSkillsChanges: [{ action: 'MOVE_UP', skill: 'C#', rationale: 'Required' }],
    wordingExamples: [],
  },
  projects: [{ projectId: 3, name: '.NET Inventory API', relevance: 'Same stack', technologies: ['Hangfire'], contributionsToEmphasize: ['Background jobs'] }],
  network: {
    matches: [{ contactId: 5, fullName: 'Sam Rivera', position: 'Engineering Manager', company: 'Acme Technologies', categories: ['Alumni'], confidence: 'EXACT' }],
    reminder: 'You have a saved connection at this company. A connection does not guarantee a referral.', note: null,
  },
  nextActions: [
    { priority: 'HIGH', type: 'CONTACT_NETWORK', text: 'Reach out to Sam Rivera.', skill: null, contactId: 5, alreadyLearningGoal: false },
    { priority: 'LOW', type: 'ADD_LEARNING_GOAL', text: 'Add RabbitMQ to your learning goals.', skill: 'RabbitMQ', contactId: null, alreadyLearningGoal: false },
  ],
  warnings: ['A project was dropped.'],
  meta: { cached: false, modelUsed: 'test-model', promptVersion: 'v1', inputTokens: 100, outputTokens: 50, latencyMs: 4200, analyzedAt: '2027-01-01T00:00:00Z', outdated: false },
  disclaimer: 'This analysis is not a hiring prediction.',
}

function Harness({ initial = null }: { initial?: Opportunity | null }) {
  const [opportunity, setOpportunity] = useState<Opportunity | null>(initial)
  return (
    <MemoryRouter>
      <JobAnalyzer opportunity={opportunity} onOpportunityChange={setOpportunity} />
    </MemoryRouter>
  )
}

const user = {
  type: async (el: HTMLElement, value: string) => void fireEvent.change(el, { target: { value } }),
  click: async (el: HTMLElement) => void fireEvent.click(el),
}

describe('JobAnalyzer', () => {
  beforeEach(() => vi.resetAllMocks())

  it('analyzes a pasted link and shows every section of the unified result', async () => {
    vi.mocked(opportunitiesApi.analyze).mockResolvedValue(OPPORTUNITY)
    render(<Harness />)

    expect(screen.getByRole('button', { name: /Analyze Opportunity/ })).toBeDisabled()
    await user.type(screen.getByLabelText('Job posting URL'), 'https://jobs.example.com/1')
    await user.click(screen.getByRole('button', { name: /Analyze Opportunity/ }))

    expect(await screen.findByText('Backend Engineer (.NET)')).toBeInTheDocument()
    expect(opportunitiesApi.analyze).toHaveBeenCalledWith({ url: 'https://jobs.example.com/1', text: '', force: false })
    expect(screen.getByText('Compatibility Assessment')).toBeInTheDocument()
    expect(screen.getByText('80%')).toBeInTheDocument()
    expect(screen.getByText('Personalized CV Strategy')).toBeInTheDocument()
    expect(screen.getByText('Prepare a .NET-focused version of your CV.')).toBeInTheDocument()
    expect(screen.getByText('Tailored CV recommended')).toBeInTheDocument()
    expect(screen.getByText('Recommended Portfolio Projects')).toBeInTheDocument()
    expect(screen.getByText('.NET Inventory API')).toBeInTheDocument()
    expect(screen.getByText('Sam Rivera')).toBeInTheDocument()
    expect(screen.getAllByRole('link', { name: 'View Contact' })[0]).toHaveAttribute('href', '/network/5')
    expect(screen.getByText(/does not guarantee a referral/)).toBeInTheDocument()
    expect(screen.getByText('Recommended Next Actions')).toBeInTheDocument()
    expect(screen.getByText('Analyzed only · not saved')).toBeInTheDocument()
    for (const label of ['Save Opportunity', 'Track Application', 'Optimize CV', 'Prepare for Interview']) {
      expect(screen.getByText(label)).toBeInTheDocument()
    }
  })

  it('on an unreadable link shows the reason, asks for the pasted text and shows no result', async () => {
    vi.mocked(opportunitiesApi.analyze).mockRejectedValueOnce(new ApiError(422, 'The site (www.linkedin.com) did not allow reading this page (HTTP 999).'))
    render(<Harness />)
    await user.type(screen.getByLabelText('Job posting URL'), 'https://www.linkedin.com/jobs/view/1')
    await user.click(screen.getByRole('button', { name: /Analyze Opportunity/ }))

    expect(await screen.findByRole('alert')).toHaveTextContent('did not allow reading this page')
    expect(screen.getByRole('alert')).toHaveTextContent('Paste the job description text')
    expect(screen.getByLabelText('Job description text')).toBeInTheDocument()
    expect(screen.queryByTestId('opportunity-result')).not.toBeInTheDocument()

    // user continues with pasted text only
    vi.mocked(opportunitiesApi.analyze).mockResolvedValueOnce(OPPORTUNITY)
    await user.type(screen.getByLabelText('Job description text'), 'Full pasted job description')
    await user.click(screen.getByRole('button', { name: /Analyze Opportunity/ }))
    expect(await screen.findByTestId('opportunity-result')).toBeInTheDocument()
  })

  it('never keeps the previous result on screen when a new analysis fails', async () => {
    vi.mocked(opportunitiesApi.analyze).mockResolvedValueOnce(OPPORTUNITY)
    render(<Harness />)
    await user.type(screen.getByLabelText('Job posting URL'), 'https://jobs.example.com/1')
    await user.click(screen.getByRole('button', { name: /Analyze Opportunity/ }))
    expect(await screen.findByTestId('opportunity-result')).toBeInTheDocument()

    vi.mocked(opportunitiesApi.analyze).mockRejectedValueOnce(new ApiError(422, 'This site\'s robots.txt does not allow automated reading of this page.'))
    await user.type(screen.getByLabelText('Job posting URL'), 'https://other.example.com/2')
    await user.click(screen.getByRole('button', { name: /Analyze Opportunity/ }))

    expect(await screen.findByRole('alert')).toHaveTextContent('robots.txt')
    expect(screen.queryByTestId('opportunity-result')).not.toBeInTheDocument()
    expect(screen.queryByText('Backend Engineer (.NET)')).not.toBeInTheDocument()
  })

  it('maps AI configuration and timeout errors to clear messages', async () => {
    vi.mocked(opportunitiesApi.analyze).mockRejectedValueOnce(new ApiError(504, 'timeout'))
    render(<Harness />)
    await user.type(screen.getByLabelText('Job posting URL'), 'https://jobs.example.com/1')
    await user.click(screen.getByRole('button', { name: /Analyze Opportunity/ }))
    expect(await screen.findByRole('alert')).toHaveTextContent('The AI request timed out')
  })

  it('saving and tracking use the dedicated endpoints and never claim an application was submitted', async () => {
    vi.mocked(opportunitiesApi.save).mockResolvedValue({ jobPostingId: 11, saved: true, applicationId: null })
    vi.mocked(opportunitiesApi.track).mockResolvedValue({ jobPostingId: 11, saved: true, applicationId: 4 })
    render(<Harness initial={OPPORTUNITY} />)

    await user.click(screen.getByRole('button', { name: /Save Opportunity/ }))
    expect(await screen.findByText(/No application was created/)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /Track Application/ }))
    expect(await screen.findByText(/it is not marked as applied/)).toBeInTheDocument()
    expect(opportunitiesApi.save).toHaveBeenCalledWith(11)
    expect(opportunitiesApi.track).toHaveBeenCalledWith(11)
  })

  it('adds a missing skill to learning goals only on explicit click', async () => {
    vi.mocked(intelligenceApi.addLearningGoal).mockResolvedValue({} as never)
    render(<Harness initial={OPPORTUNITY} />)
    expect(intelligenceApi.addLearningGoal).not.toHaveBeenCalled()
    await user.click(screen.getByRole('button', { name: 'Add RabbitMQ to Learning Goals' }))
    await waitFor(() => expect(intelligenceApi.addLearningGoal).toHaveBeenCalledWith('RabbitMQ', 3))
    expect((await screen.findAllByText('In learning goals')).length).toBeGreaterThan(0)
  })
})

describe('CareerRecommendations', () => {
  const RECS: CareerRecommendations = {
    scope: { totalPostings: 14, analyzedPostings: 12, currentAnalyses: 12, outdatedExcluded: 0, duplicatesIgnored: 1, minimumRequired: 3, sufficient: true, note: null },
    frequentSkills: [{ name: 'RabbitMQ', jobCount: 8, percent: 66.7, mandatoryCount: 5, gapCount: 8, mandatoryGapCount: 5, userLevel: 2, skillId: 1, learningGoal: false }],
    recurringGaps: [],
    frequentlyUnmetMandatory: [{ name: 'RabbitMQ', category: 'SKILL', jobCount: 5, analyzedJobs: 12 }],
    learningPriorities: [{ name: 'RabbitMQ', skillId: 1, userLevel: 2, learningGoal: false, jobCount: 8, analyzedJobs: 12, mandatoryCount: 5,
      rationale: 'RabbitMQ appears in 8 of your 12 analyzed job postings (required in 5). Your current level is 2/5. It is still a gap in 8 of them.' }],
    targetRoles: [{ title: 'Backend Engineer', jobCount: 9, averageTechnicalScore: 71.5, matchesProfileTarget: true, examples: [{ jobPostingId: 3, company: 'Acme' }] }],
    disclaimer: '',
  }

  it('shows evidence-based priorities with counts, level and scope, and acts only on click', async () => {
    vi.mocked(intelligenceApi.recommendations).mockResolvedValue(RECS)
    vi.mocked(intelligenceApi.addLearningGoal).mockResolvedValue({} as never)
    render(<MemoryRouter><RecommendationsCard reloadKey={0} careerGoal="Backend Engineer" /></MemoryRouter>)

    expect(await screen.findByText(/appears in 8 of your 12 analyzed job postings/)).toBeInTheDocument()
    expect(screen.getByText('Your level 2/5')).toBeInTheDocument()
    expect(screen.getByText(/Based on 12 current, unique analyzed job postings/)).toBeInTheDocument()
    expect(screen.getByText(/Not a survey of the whole job market/)).toBeInTheDocument()
    expect(intelligenceApi.addLearningGoal).not.toHaveBeenCalled()
    await user.click(screen.getByRole('button', { name: 'Add to Learning Goals' }))
    expect(intelligenceApi.addLearningGoal).toHaveBeenCalledWith('RabbitMQ', 3)
    expect(screen.getByRole('button', { name: 'Create RabbitMQ Roadmap' })).toBeInTheDocument()
  })

  it('shows the insufficient-data note and no learning priorities', async () => {
    vi.mocked(intelligenceApi.recommendations).mockResolvedValue({
      ...RECS, learningPriorities: [], frequentSkills: [], frequentlyUnmetMandatory: [], targetRoles: [],
      scope: { ...RECS.scope, currentAnalyses: 1, sufficient: false, note: 'Only 1 current analysis(es): at least 3 are needed before learning priorities are suggested.' },
    })
    render(<MemoryRouter><RecommendationsCard reloadKey={0} careerGoal={null} /></MemoryRouter>)
    expect(await screen.findByText(/at least 3 are needed/)).toBeInTheDocument()
    expect(screen.queryByText('Recommended learning priorities')).not.toBeInTheDocument()
  })
})
