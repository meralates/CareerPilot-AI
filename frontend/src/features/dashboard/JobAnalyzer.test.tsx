import { fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { useState } from 'react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { intelligenceApi } from '@/api/intelligence'
import { jobApi } from '@/api/job'
import { opportunitiesApi } from '@/api/opportunities'
import type { CareerRecommendations, Opportunity } from '@/api/types'
import { ApiError } from '@/lib/apiClient'
import { CareerRecommendations as RecommendationsCard } from './CareerRecommendations'
import { JobAnalyzer } from './JobAnalyzer'

vi.mock('@/api/opportunities', () => ({ opportunitiesApi: { analyze: vi.fn(), get: vi.fn(), save: vi.fn(), track: vi.fn() } }))
vi.mock('@/api/intelligence', () => ({ intelligenceApi: { recommendations: vi.fn(), addLearningGoal: vi.fn() } }))
vi.mock('@/api/job', () => ({ jobApi: { get: vi.fn() } }))
vi.mock('@/api/roadmaps', () => ({ roadmapsApi: { createManual: vi.fn() } }))

const OPPORTUNITY: Opportunity = {
  job: { id: 11, company: 'Acme Technologies', position: 'Backend Engineer (.NET)', seniority: 'Mid', location: 'Istanbul', workMode: 'HYBRID', url: null, deadline: null },
  saved: false,
  tracked: false,
  decision: {
    recommendation: 'CONSIDER_APPLYING', label: 'Consider Applying', reason: 'Good technical match with one mandatory requirement to address.',
    mandatory: { total: 3, met: 2, partial: 0, missing: 1, unverified: 0 },
    strengths: ['C#', 'ASP.NET Core'], concerns: ['Mandatory requirement not covered: Kubernetes'],
  },
  compatibility: {
    id: 1, jobPostingId: 11, resumeId: 1, status: 'SUCCESS', modelUsed: 'test-model', promptVersion: 'v1', technicalScore: 80, coverageRate: 100,
    experienceEligibility: null, educationEligibility: null, languageEligibility: null, outdated: false, errorMessage: null,
    inputTokens: 10, outputTokens: 10, createdAt: '2027-01-01T00:00:00Z', disclaimer: 'Not a hiring probability.',
    requirements: [
      { id: 1, category: 'SKILL', name: 'C#', description: 'C# required', importance: 'MANDATORY', minimumLevel: null, matchStatus: 'MET', sourceEvidence: 'C# required', userEvidence: 'ASP.NET Core APIs', weight: 2 },
      { id: 2, category: 'SKILL', name: 'RabbitMQ', description: 'Messaging', importance: 'PREFERRED', minimumLevel: null, matchStatus: 'MISSING', sourceEvidence: 'RabbitMQ plus', userEvidence: null, weight: 1 },
      { id: 3, category: 'SKILL', name: 'Docker', description: 'Docker or Kubernetes', importance: 'MANDATORY', minimumLevel: null, matchStatus: 'MET', sourceEvidence: 'Docker', userEvidence: 'Docker Compose', weight: 2, alternativeGroup: 'containers', evidenceBasis: 'DIRECT', coveredByAlternative: false },
      { id: 4, category: 'SKILL', name: 'Kubernetes', description: 'Docker or Kubernetes', importance: 'MANDATORY', minimumLevel: null, matchStatus: 'MISSING', sourceEvidence: 'Kubernetes', userEvidence: null, weight: 2, alternativeGroup: 'containers', evidenceBasis: 'NONE', coveredByAlternative: true },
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
  meta: { cached: false, modelUsed: 'test-model', promptVersion: 'v1', inputTokens: 100, outputTokens: 50, latencyMs: 4200, analyzedAt: '2027-01-01T00:00:00Z', outdated: false, rulesOutdated: false },
  disclaimer: 'This analysis is not a hiring prediction.',
}

const decisionReason = OPPORTUNITY.decision.reason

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

  it('analyzes a pasted link from the single field and shows a compact decision summary first', async () => {
    vi.mocked(opportunitiesApi.analyze).mockResolvedValue(OPPORTUNITY)
    render(<Harness />)

    expect(screen.getByRole('button', { name: /Analyze Opportunity/ })).toBeDisabled()
    const field = screen.getByPlaceholderText('Paste a job posting link or the full job description...')
    expect(screen.getAllByRole('textbox')).toHaveLength(1) // one field only: no separate URL / text inputs
    await user.type(field, 'https://jobs.example.com/1')
    expect(screen.getByText('Link detected')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /Analyze Opportunity/ }))

    expect(await screen.findByText('Backend Engineer (.NET)')).toBeInTheDocument()
    expect(opportunitiesApi.analyze).toHaveBeenCalledWith({ input: 'https://jobs.example.com/1', force: false })

    const summary = within(screen.getByTestId('decision-summary'))
    expect(summary.getByText('Consider Applying')).toBeInTheDocument()
    expect(summary.getByText('80%')).toBeInTheDocument()
    expect(summary.getByLabelText('Mandatory requirement status')).toHaveTextContent('2/3')
    expect(summary.getByText('Your Java-centred CV undersells your .NET experience.')).toBeInTheDocument()
    expect(summary.getByText('Unmet mandatory requirements')).toBeInTheDocument()
    expect(summary.getByText('None found.')).toBeInTheDocument() // Kubernetes is covered by Docker
    expect(summary.queryByText(decisionReason)).not.toBeInTheDocument() // one assessment, not two
    expect(summary.getByText('Prepare a .NET-focused version of your CV.')).toBeInTheDocument()  // CV strategy visible in the summary
    expect(summary.getByText('.NET Inventory API')).toBeInTheDocument()                          // portfolio visible in the summary
    expect(summary.getByRole('link', { name: 'Sam Rivera' })).toHaveAttribute('href', '/network/5') // network visible in the summary
    expect(summary.getByText(/Reach out to Sam Rivera/)).toBeInTheDocument()                     // top actions
    expect(summary.getByText(/not a hiring prediction/)).toBeInTheDocument()
    expect(screen.getByText('Analyzed only · not saved')).toBeInTheDocument()
    for (const label of ['Save Opportunity', 'Track Application', 'Optimize CV', 'Prepare for Interview']) {
      expect(screen.getByText(label)).toBeInTheDocument()
    }
    // the posting text is folded away and the user is taken to the result
    expect(screen.queryByRole('textbox')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Edit Job Description/ })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Analyze Another Job/ })).toBeInTheDocument()
    // technical details are not part of the summary
    expect(screen.queryByText('test-model')).not.toBeInTheDocument()
  })

  it('keeps the detailed sections collapsed until opened, and shows each requirement once', async () => {
    render(<Harness initial={OPPORTUNITY} />)
    const sections = [
      'Detailed Compatibility Analysis',
      'Personalized CV Strategy',
      'Project Details',
      'Learning Recommendations',
      'Analysis Details',
    ]
    for (const name of sections) {
      expect(screen.getByRole('button', { name: new RegExp(name) })).toHaveAttribute('aria-expanded', 'false')
    }
    expect(screen.queryByRole('heading', { name: /Mandatory requirements/ })).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /Detailed Compatibility Analysis/ }))
    expect(screen.getByRole('button', { name: /Detailed Compatibility Analysis/ })).toHaveAttribute('aria-expanded', 'true')
    expect(screen.getByRole('heading', { name: /Mandatory requirements/ })).toBeInTheDocument()
    expect(screen.getAllByText('C#')).toHaveLength(2) // once as a CV suggestion, once in the detailed list — not per status card
    expect(screen.getByText('Any one of these is enough')).toBeInTheDocument()
    expect(screen.getByText('covered by an alternative')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /Detailed Compatibility Analysis/ }))
    expect(screen.queryByRole('heading', { name: /Mandatory requirements/ })).not.toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /Analysis Details/ }))
    expect(screen.getByText('test-model')).toBeInTheDocument()
  })

  it('shows the LinkedIn access message without any request and lets the user paste the text in the same field', async () => {
    render(<Harness />)
    const field = screen.getByLabelText('Job link or description')
    await user.type(field, 'https://www.linkedin.com/jobs/view/123456789/?trackingId=abc&refId=' + 'x'.repeat(1500))
    await user.click(screen.getByRole('button', { name: /Analyze Opportunity/ }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'LinkedIn restricts automated access to job postings. Please paste the job description below to continue.',
    )
    expect(opportunitiesApi.analyze).not.toHaveBeenCalled()
    expect(screen.queryByTestId('opportunity-result')).not.toBeInTheDocument()

    // user continues in the SAME field with the pasted text
    vi.mocked(opportunitiesApi.analyze).mockResolvedValueOnce(OPPORTUNITY)
    await user.type(field, 'Full pasted job description for the role.')
    expect(screen.getByText(/Job description detected/)).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /Analyze Opportunity/ }))
    expect(await screen.findByTestId('opportunity-result')).toBeInTheDocument()
    expect(opportunitiesApi.analyze).toHaveBeenCalledWith({ input: 'Full pasted job description for the role.', force: false })
  })

  it('on an unreadable link shows the reason, asks for the pasted text and shows no result', async () => {
    vi.mocked(opportunitiesApi.analyze).mockRejectedValueOnce(new ApiError(422, 'The site (jobs.example.com) did not allow reading this page (HTTP 403).'))
    render(<Harness />)
    await user.type(screen.getByLabelText('Job link or description'), 'https://jobs.example.com/view/1')
    await user.click(screen.getByRole('button', { name: /Analyze Opportunity/ }))

    expect(await screen.findByRole('alert')).toHaveTextContent('did not allow reading this page')
    expect(screen.getByRole('alert')).toHaveTextContent('Replace the link with the job description text')
    expect(screen.queryByTestId('opportunity-result')).not.toBeInTheDocument()
  })

  it('shows a field-specific validation message instead of a generic one', async () => {
    vi.mocked(opportunitiesApi.analyze).mockRejectedValueOnce(new ApiError(400, 'input: The input is too long (maximum 30000 characters).'))
    render(<Harness />)
    await user.type(screen.getByLabelText('Job link or description'), 'a very long description')
    await user.click(screen.getByRole('button', { name: /Analyze Opportunity/ }))
    expect(await screen.findByRole('alert')).toHaveTextContent('The input is too long')
    expect(screen.getByRole('alert')).not.toHaveTextContent('invalid fields')
  })

  it('never keeps the previous result on screen when a new analysis fails', async () => {
    vi.mocked(opportunitiesApi.analyze).mockResolvedValueOnce(OPPORTUNITY)
    render(<Harness />)
    const field = screen.getByLabelText('Job link or description')
    await user.type(field, 'https://jobs.example.com/1')
    await user.click(screen.getByRole('button', { name: /Analyze Opportunity/ }))
    expect(await screen.findByTestId('opportunity-result')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /Edit Job Description/ }))
    const reopened = await screen.findByLabelText('Job link or description')
    expect(reopened).toHaveValue('https://jobs.example.com/1')

    vi.mocked(opportunitiesApi.analyze).mockRejectedValueOnce(new ApiError(422, 'This site\'s robots.txt does not allow automated reading of this page.'))
    await user.type(reopened, 'https://other.example.com/2')
    await user.click(screen.getByRole('button', { name: /Analyze Opportunity/ }))

    expect(await screen.findByRole('alert')).toHaveTextContent('robots.txt')
    expect(screen.queryByTestId('opportunity-result')).not.toBeInTheDocument()
    expect(screen.queryByText('Backend Engineer (.NET)')).not.toBeInTheDocument()
  })

  it('flags an analysis from earlier rules and offers re-analysis only on click', async () => {
    const old = { ...OPPORTUNITY, meta: { ...OPPORTUNITY.meta, rulesOutdated: true, promptVersion: 'v1' } }
    vi.mocked(opportunitiesApi.analyze).mockResolvedValueOnce(old).mockResolvedValueOnce(OPPORTUNITY)
    render(<Harness />)
    await user.type(screen.getByLabelText('Job link or description'), 'https://jobs.example.com/1')
    await user.click(screen.getByRole('button', { name: /Analyze Opportunity/ }))

    expect(await screen.findByText(/created with earlier analysis rules/)).toBeInTheDocument()
    expect(opportunitiesApi.analyze).toHaveBeenCalledTimes(1)
    await user.click(screen.getAllByRole('button', { name: /Re-analyze with current profile/ })[0])
    await waitFor(() => expect(opportunitiesApi.analyze).toHaveBeenCalledTimes(2))
    expect(opportunitiesApi.analyze).toHaveBeenLastCalledWith({ input: 'https://jobs.example.com/1', force: true })
    await waitFor(() => expect(screen.queryByText(/created with earlier analysis rules/)).not.toBeInTheDocument())
  })

  it('re-analyzes and edits an opened analysis with its own posting text, and can start another job', async () => {
    vi.mocked(jobApi.get).mockResolvedValue({ fullText: 'Stored posting text of this job.' } as never)
    vi.mocked(opportunitiesApi.analyze).mockResolvedValueOnce(OPPORTUNITY)
    render(<Harness initial={OPPORTUNITY} />)

    await user.click(screen.getByRole('button', { name: 'Re-analyze' }))
    await waitFor(() =>
      expect(opportunitiesApi.analyze).toHaveBeenCalledWith({ input: 'Stored posting text of this job.', force: true }),
    )
    expect(jobApi.get).toHaveBeenCalledWith(11)

    await user.click(await screen.findByRole('button', { name: /Analyze Another Job/ }))
    expect(screen.queryByTestId('opportunity-result')).not.toBeInTheDocument()
    expect(screen.getByLabelText('Job link or description')).toHaveValue('')
  })

  it('lists an unmet "A or B" mandatory choice once', () => {
    const requirements = OPPORTUNITY.compatibility.requirements.map((r) =>
      r.alternativeGroup ? { ...r, matchStatus: 'MISSING' as const, coveredByAlternative: false } : r,
    )
    render(<Harness initial={{ ...OPPORTUNITY, compatibility: { ...OPPORTUNITY.compatibility, requirements } }} />)
    expect(within(screen.getByTestId('decision-summary')).getByText('Docker or Kubernetes')).toBeInTheDocument()
  })

  it('maps AI configuration and timeout errors to clear messages', async () => {
    vi.mocked(opportunitiesApi.analyze).mockRejectedValueOnce(new ApiError(504, 'timeout'))
    render(<Harness />)
    await user.type(screen.getByLabelText('Job link or description'), 'https://jobs.example.com/1')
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
