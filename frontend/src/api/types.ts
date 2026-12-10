// Backend DTO'larıyla birebir eşleşen tipler (bkz. docs/API.md).

export interface EntitySummary {
  id: number
  name: string
}

// --- Profile ---

export interface Profile {
  id: number
  fullName: string
  targetPosition: string | null
  updatedAt: string
  email: string | null
  phone: string | null
  location: string | null
  linkedinUrl: string | null
  githubUrl: string | null
  websiteUrl: string | null
  /** Manually written summary; null when the user has not written one. */
  professionalSummary: string | null
  /** Deterministic summary built from saved profile data (no AI); null when there is not enough data. */
  generatedSummary: string | null
  hasPhoto: boolean
}

export interface ProfileUpdateInput {
  fullName: string
  targetPosition?: string | null
  email?: string | null
  phone?: string | null
  location?: string | null
  linkedinUrl?: string | null
  githubUrl?: string | null
  websiteUrl?: string | null
  professionalSummary?: string | null
}

export type CvSection =
  | 'SUMMARY'
  | 'EXPERIENCE'
  | 'EDUCATION'
  | 'SKILLS'
  | 'PROJECTS'
  | 'CERTIFICATIONS'
  | 'LANGUAGES'
  | 'LINKS'

export interface CvExportInput {
  sections: CvSection[]
  projectIds: number[]
  includePhoto: boolean
}

// --- Education ---

export interface Education {
  id: number
  institution: string
  degree: string | null
  fieldOfStudy: string | null
  startDate: string | null
  endDate: string | null
  description: string | null
}

export type EducationInput = Omit<Education, 'id'>

// --- Work experience ---

export type EmploymentType = 'FULL_TIME' | 'PART_TIME' | 'INTERNSHIP' | 'FREELANCE' | 'CONTRACT'

export interface WorkExperience {
  id: number
  company: string
  title: string
  employmentType: EmploymentType
  startDate: string | null
  endDate: string | null
  current: boolean
  description: string | null
}

export type WorkExperienceInput = Omit<WorkExperience, 'id'>

// --- Certificate ---

export interface Certificate {
  id: number
  name: string
  issuingOrganization: string | null
  issueDate: string | null
  expiryDate: string | null
  credentialUrl: string | null
}

export type CertificateInput = Omit<Certificate, 'id'>

// --- Skill ---

export type LearningStatus = 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED'

export interface SkillResource {
  id?: number
  title: string
  url: string | null
  notes: string | null
}

export interface Skill {
  id: number
  name: string
  category: string | null
  currentLevel: number
  targetLevel: number
  learningStatus: LearningStatus
  notes: string | null
  learningGoal: string | null
  targetDate: string | null
  resources: SkillResource[]
  relatedProjects: EntitySummary[]
  /** true only when the user explicitly created a learning goal for this skill. */
  learningGoalActive: boolean
}

/** Skill inventory fields only (My Skills). Learning goals use {@link LearningGoalInput}. */
export interface SkillInput {
  name: string
  category?: string | null
  currentLevel: number
  notes?: string | null
}

export interface LearningGoalInput {
  targetLevel: number
  learningStatus: LearningStatus
  learningObjective?: string | null
  targetDate?: string | null
  resources: SkillResource[]
}

// --- Project ---

export type ProjectStatus = 'PLANNED' | 'IN_PROGRESS' | 'COMPLETED'

export interface Project {
  id: number
  name: string
  description: string | null
  status: ProjectStatus
  techStack: string | null
  architectureNotes: string | null
  responsibilities: string | null
  challenges: string | null
  evidenceUrl: string | null
  demoUrl: string | null
  relatedSkills: EntitySummary[]
}

export interface ProjectInput {
  name: string
  description?: string | null
  status: ProjectStatus
  techStack?: string | null
  architectureNotes?: string | null
  responsibilities?: string | null
  challenges?: string | null
  evidenceUrl?: string | null
  demoUrl?: string | null
  relatedSkillIds: number[]
}

// --- Resume ---

export type ResumeType = 'MASTER' | 'APPLICATION'

export interface Resume {
  id: number
  type: ResumeType
  sourceFileName: string | null
  hasFile: boolean
  textExtracted: boolean
  extractedText: string | null
  version: number
  createdAt: string
  updatedAt: string
}

// --- Job posting ---

export type WorkMode = 'REMOTE' | 'HYBRID' | 'ON_SITE'

export interface JobPosting {
  id: number
  company: string
  position: string
  seniority: string | null
  location: string | null
  workMode: WorkMode | null
  url: string | null
  fullText: string
  salary: number | null
  deadline: string | null
  createdAt: string
  employmentType?: string | null
  experienceRequirements?: string | null
  technicalRequirements?: string[]
  source?: string | null
  importOrigin?: 'MANUAL' | 'SMART_IMPORT' | 'BULK_IMPORT' | 'DISCOVERY'
}

export interface JobPostingInput {
  employmentType?: string | null
  experienceRequirements?: string | null
  technicalRequirements?: string[] | null
  source?: string | null
  company: string
  position: string
  seniority?: string | null
  location?: string | null
  workMode?: WorkMode | null
  url?: string | null
  fullText: string
  salary?: number | null
  deadline?: string | null
}

export interface PagedResponse<T> {
  items: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

// --- Application ---

export type ApplicationSource = 'LINKEDIN' | 'CAREER_SITE' | 'NETWORK' | 'DIRECT_CV' | 'OTHER'
export type ApplicationStatus =
  | 'SAVED'
  | 'APPLIED'
  | 'ASSESSMENT'
  | 'INTERVIEW'
  | 'OFFER'
  | 'REJECTED'
  | 'WITHDRAWN'

/** Durum değişikliğinin kaynağı: yalnızca COMPANY_RESPONSE gerçek şirket geri dönüşü sayılır. */
export type ResponseSource = 'USER_UPDATE' | 'COMPANY_RESPONSE' | 'AUTO_ACKNOWLEDGEMENT'

export interface StatusEvent {
  id: number
  status: ApplicationStatus
  eventAt: string
  notes: string | null
  responseSource: ResponseSource
  /** Yalnızca INTERVIEW kayıtları için planlanan mülakat zamanı (ISO instant). */
  scheduledAt: string | null
}

export interface Application {
  id: number
  jobPostingId: number
  resumeId: number | null
  referralContactId: number | null
  source: ApplicationSource
  appliedDate: string | null
  status: ApplicationStatus
  notes: string | null
  firstResponseAt: string | null
  interviewDates: string[]
  statusHistory: StatusEvent[]
  rejectionReason?: RejectionReason | null
  companyFeedback?: string | null
  company?: string
  position?: string
}

export interface ApplicationInput {
  jobPostingId: number
  resumeId?: number | null
  referralContactId?: number | null
  source: ApplicationSource
  appliedDate?: string | null
  status: ApplicationStatus
  notes?: string | null
}

// --- Network ---

export type ContactStatus = 'NOT_CONTACTED' | 'CONTACTED' | 'IN_CONVERSATION' | 'INACTIVE'
export type ReferralStatus = 'NOT_REQUESTED' | 'REQUESTED' | 'PROVIDED' | 'DECLINED'

export interface Category {
  id: number
  name: string
}

export interface Contact {
  id: number
  fullName: string
  company: string | null
  title: string | null
  university: string | null
  graduationYear: number | null
  linkedinUrl: string | null
  email: string | null
  phone: string | null
  contactStatus: ContactStatus
  referralStatus: ReferralStatus
  notes: string | null
  categories: Category[]
}

export interface ContactInput {
  fullName: string
  company?: string | null
  title?: string | null
  university?: string | null
  graduationYear?: number | null
  linkedinUrl?: string | null
  email?: string | null
  phone?: string | null
  contactStatus: ContactStatus
  referralStatus: ReferralStatus
  notes?: string | null
  categoryIds: number[]
}

export interface Interaction {
  id: number
  interactionDate: string
  followUpDate: string | null
  notes: string | null
}

export type InteractionInput = Omit<Interaction, 'id'>

export interface Referral {
  id: number
  status: ReferralStatus
  referralDate: string | null
  notes: string | null
}

export type ReferralInput = Omit<Referral, 'id'>

// --- Language ---

export type LanguageProficiency = 'BASIC' | 'CONVERSATIONAL' | 'PROFESSIONAL' | 'FLUENT' | 'NATIVE'

export interface Language {
  id: number
  name: string
  proficiency: LanguageProficiency
}

export type LanguageInput = Omit<Language, 'id'>

// --- AI CV parsing ---

export interface CvEducationItem {
  institution: string
  degree: string | null
  fieldOfStudy: string | null
  startDate: string | null
  endDate: string | null
  description: string | null
}

export interface CvWorkExperienceItem {
  company: string
  title: string
  employmentType: EmploymentType
  startDate: string | null
  endDate: string | null
  current: boolean
  description: string | null
}

export interface CvSkillItem {
  name: string
  category: string | null
  evidence: string | null
}

export interface CvProjectItem {
  name: string
  description: string | null
  techStack: string | null
}

export interface CvCertificationItem {
  name: string
  issuingOrganization: string | null
  issueDate: string | null
  expiryDate: string | null
}

export interface CvLanguageItem {
  name: string
  proficiency: LanguageProficiency | null
}

export interface CvExtractionData {
  education: CvEducationItem[]
  workExperience: CvWorkExperienceItem[]
  internships: CvWorkExperienceItem[]
  technicalSkills: CvSkillItem[]
  projects: CvProjectItem[]
  certifications: CvCertificationItem[]
  languages: CvLanguageItem[]
}

export type ParseStatus = 'SUCCESS' | 'FAILED'

export interface ResumeParseResult {
  id: number
  resumeId: number
  status: ParseStatus
  modelUsed: string
  promptVersion: string
  extractedData: CvExtractionData | null
  errorMessage: string | null
  inputTokens: number | null
  outputTokens: number | null
  createdAt: string
}

export interface ApplyParseRequest {
  education: EducationInput[]
  workExperience: WorkExperienceInput[]
  certificates: CertificateInput[]
  skills: SkillInput[]
  projects: ProjectInput[]
  languages: LanguageInput[]
}

export interface ApplyParseResult {
  educationCreated: number
  workExperienceCreated: number
  certificatesCreated: number
  skillsCreated: number
  projectsCreated: number
  languagesCreated: number
}

// --- AI Job Compatibility Analysis (FR-04) ---

export type RequirementCategory = 'SKILL' | 'EXPERIENCE' | 'EDUCATION' | 'LANGUAGE' | 'CERTIFICATION' | 'SOFT_SKILL'
export type RequirementImportance = 'MANDATORY' | 'PREFERRED' | 'UNSPECIFIED'
export type RequirementMatchStatus = 'MET' | 'PARTIAL' | 'MISSING' | 'UNVERIFIED'
export type AnalysisStatus = 'SUCCESS' | 'FAILED'

export interface RequirementItem {
  id: number
  category: RequirementCategory
  name: string
  description: string
  importance: RequirementImportance
  minimumLevel: string | null
  matchStatus: RequirementMatchStatus
  sourceEvidence: string | null
  userEvidence: string | null
  weight: number
  /** "A OR B" alternatives share a label and count as one requirement. */
  alternativeGroup?: string | null
  evidenceBasis?: 'DIRECT' | 'SELF_RATED' | 'RELATED' | 'NONE' | null
  /** Another alternative already satisfies this requirement, so it is not a gap. */
  coveredByAlternative?: boolean
}

export interface JobAnalysis {
  id: number
  jobPostingId: number
  resumeId: number
  status: AnalysisStatus
  modelUsed: string
  promptVersion: string
  technicalScore: number | null
  coverageRate: number | null
  experienceEligibility: RequirementMatchStatus | null
  educationEligibility: RequirementMatchStatus | null
  languageEligibility: RequirementMatchStatus | null
  outdated: boolean
  errorMessage: string | null
  inputTokens: number | null
  outputTokens: number | null
  createdAt: string
  requirements: RequirementItem[]
  disclaimer: string
}

// --- AI CV Optimizer (FR-09) ---

export type RecommendationCategory =
  | 'MISSING_WEAK_EMPHASIS'
  | 'SKILL_TO_HIGHLIGHT'
  | 'PROJECT_TO_HIGHLIGHT'
  | 'UNNECESSARY_CONTENT'
  | 'WORDING_IMPROVEMENT'

export type Priority = 'HIGH' | 'MEDIUM' | 'LOW'

export interface Recommendation {
  category: RecommendationCategory
  title: string
  currentPhrasing: string | null
  suggestedPhrasing: string | null
  rationale: string
  priority: Priority
  evidence: string | null
}

export interface CvOptimization {
  id: number
  jobPostingId: number
  resumeId: number | null
  status: AnalysisStatus
  modelUsed: string
  promptVersion: string
  outdated: boolean
  errorMessage: string | null
  inputTokens: number | null
  outputTokens: number | null
  createdAt: string
  recommendations: Recommendation[]
  disclaimer: string
}

// --- AI Interview Preparation (FR-10) ---

export interface StudyTopic {
  topic: string
  subtopics: string[]
  priority: Priority
  reason: string
  keyPoints: string[]
  relevantProjects: string[]
  skillGap: string | null
}

export interface InterviewPreparation {
  id: number
  jobPostingId: number
  status: AnalysisStatus
  modelUsed: string
  promptVersion: string
  outdated: boolean
  errorMessage: string | null
  inputTokens: number | null
  outputTokens: number | null
  createdAt: string
  topics: StudyTopic[]
  disclaimer: string
}

// --- Bulk Job Analysis (FR-06) ---

export interface JobPostingAnalysisStatus {
  jobPostingId: number
  company: string
  position: string
  seniority: string | null
  hasAnalysis: boolean
  outdated: boolean
  /** false: analyzed on the Dashboard but not saved. */
  saved?: boolean
}

export interface TechnologyFrequency {
  name: string
  occurrenceCount: number
  mandatoryCount: number
  preferredCount: number
  unspecifiedCount: number
  metCount: number
  partialCount: number
  missingCount: number
  unverifiedCount: number
}

export interface ImportanceDistribution {
  mandatory: number
  preferred: number
  unspecified: number
}

export interface MatchDistribution {
  met: number
  partial: number
  missing: number
  unverified: number
}

export interface BulkJobAnalysisResult {
  selectedCount: number
  analyzedCount: number
  notAnalyzedCount: number
  outdatedCount: number
  coverageRate: number | null
  notAnalyzedJobPostings: JobPostingAnalysisStatus[]
  outdatedJobPostings: JobPostingAnalysisStatus[]
  importanceDistribution: ImportanceDistribution
  matchDistribution: MatchDistribution
  technologyFrequency: TechnologyFrequency[]
  topSkillGaps: TechnologyFrequency[]
  disclaimer: string
}

// --- AI Career Roadmap (FR-07) ---

export type RoadmapTaskStatus = 'PENDING' | 'DONE'

export interface PracticalTask {
  id: number
  monthIndex: number
  description: string
  status: RoadmapTaskStatus
  relatedSkillName: string | null
  relatedProjectName: string | null
  dueDate: string | null
  topicId: number | null
  weekIndex: number | null
  priority: TaskPriority
  notes: string | null
  origin: RoadmapOrigin
  userModified: boolean
  completedAt: string | null
}

export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH'
export type RoadmapOrigin = 'AI' | 'MANUAL'
export type RoadmapLifecycle = 'ACTIVE' | 'COMPLETED' | 'ARCHIVED'

export interface RoadmapTopic {
  id: number
  monthIndex: number
  title: string
  description: string | null
  priority: TaskPriority
  origin: RoadmapOrigin
}

export interface RoadmapSkillTarget {
  id: number
  skillId: number | null
  skillName: string
  currentLevel: number | null
  desiredLevel: number | null
}

export interface RoadmapSummary {
  id: number
  title: string
  targetRole: string
  origin: RoadmapOrigin
  lifecycle: RoadmapLifecycle
  horizonMonths: number
  startDate: string | null
  createdAt: string
  completedTaskCount: number
  totalTaskCount: number
  progressPercentage: number | null
}

export interface RoadmapParams {
  title: string
  targetRole: string
  durationMonths: number
  weeklyStudyHours?: number | null
  startDate?: string | null
  skills: { skillId?: number; skillName?: string; desiredLevel?: number | null }[]
  personalObjectives?: string | null
  jobPostingIds?: number[]
}

export interface TaskPatch {
  title?: string
  monthIndex?: number
  weekIndex?: number
  dueDate?: string
  priority?: TaskPriority
  notes?: string
  topicId?: number
  clearTopic?: boolean
  status?: RoadmapTaskStatus
}

export interface MonthlyPlan {
  monthIndex: number
  topics: RoadmapTopic[]
  objective: string | null
  prioritySkills: string[]
  technicalSubtopics: string[]
  suggestedPortfolioProjects: string[]
  completionCriteria: string[]
  skillGapRationale: string
  tasks: PracticalTask[]
  completedTaskCount: number
  totalTaskCount: number
}

export interface Roadmap {
  id: number
  title: string
  targetRole: string
  origin: RoadmapOrigin
  lifecycle: RoadmapLifecycle
  weeklyStudyHours: number | null
  startDate: string | null
  personalObjectives: string | null
  skillTargets: RoadmapSkillTarget[]
  horizonMonths: number
  status: AnalysisStatus
  modelUsed: string
  promptVersion: string
  outdated: boolean
  errorMessage: string | null
  inputTokens: number | null
  outputTokens: number | null
  createdAt: string
  sourceJobPostingIds: number[]
  months: MonthlyPlan[]
  completedTaskCount: number
  totalTaskCount: number
  progressPercentage: number | null
  disclaimer: string
}

// --- Dashboard ---

export interface DashboardOverview {
  totalApplications: number
  activeApplications: number
  upcomingInterviews: number
  pendingFollowUps: number
  learningProgress: { inProgressGoals: number; tasksDone: number; tasksTotal: number; percent: number | null }
}

export interface DashboardData {
  overview: DashboardOverview
  recentApplications: {
    applicationId: number
    jobPostingId: number
    company: string
    position: string
    status: ApplicationStatus
    appliedDate: string | null
    createdAt: string
  }[]
  upcomingDeadlines: { jobPostingId: number; company: string; position: string; deadline: string; daysLeft: number }[]
  upcomingInterviews: {
    applicationId: number
    jobPostingId: number
    company: string
    position: string
    date: string
    time: string
  }[]
  followUps: { contactId: number; contactName: string; company: string | null; followUpDate: string; overdue: boolean }[]
  careerGoal: string | null
  learningGoals: {
    skillId: number
    name: string
    currentLevel: number
    targetLevel: number
    learningGoal: string | null
    targetDate: string | null
  }[]
  roadmap: {
    roadmapId: number
    targetRole: string
    horizonMonths: number
    tasksDone: number
    tasksTotal: number
    percent: number | null
    outdated: boolean
  } | null
  recentAnalyses: {
    analysisId: number
    jobPostingId: number
    company: string
    position: string
    technicalScore: number | null
    createdAt: string
    /** false: analyzed only (draft), not yet saved to Job Management. */
    saved?: boolean
    outdated?: boolean
    /** Older analyses of the same opportunity (kept in Job Management > analysis history). */
    earlierVersions?: number
  }[]
}

// --- Calendar ---

export type CalendarEventType =
  | 'APPLICATION_DEADLINE'
  | 'INTERVIEW'
  | 'NETWORK_FOLLOW_UP'
  | 'LEARNING_DEADLINE'
  | 'PERSONAL'

export interface CalendarEntry {
  id: string
  source: 'AUTOMATIC' | 'MANUAL'
  type: CalendarEventType
  title: string
  date: string
  time: string | null
  description: string | null
  completed: boolean | null
  link: { type: 'JOB' | 'CONTACT' | 'LEARNING'; id: number | null; label: string } | null
  manualEventId: number | null
}

export interface CalendarEventInput {
  title: string
  eventType: CalendarEventType
  date: string
  time?: string | null
  description?: string | null
  jobPostingId?: number | null
  contactId?: number | null
}

export interface CalendarEventDetail extends Required<Omit<CalendarEventInput, 'time' | 'description'>> {
  id: number
  time: string | null
  description: string | null
}

// --- Insights ---

export interface RateMetric {
  numerator: number
  denominator: number
  percentage: number | null
  /** Payda 1 veya 2: gerçek oran, ama "Small sample size" uyarısı gerekir. */
  smallSample: boolean
  sufficientData: boolean
}

export interface InsightsData {
  metrics: {
    totalApplications: number
    activeApplications: number
    responseRate: RateMetric
    interviewRate: RateMetric
    offerCount: number
    rejectionCount: number
    averageResponseTime: { days: number | null; sampleSize: number; smallSample: boolean; sufficientData: boolean }
  }
  granularity: 'WEEK' | 'MONTH'
  applicationsOverTime: { start: string; count: number }[]
  statusDistribution: { label: string; count: number }[]
  sources: { label: string; count: number }[]
  targetRoles: { label: string; count: number }[]
  seniority: { label: string; count: number }[]
  funnel: { stage: string; count: number; percentOfApplied: number | null }[]
  filterOptions: { targetRoles: string[] }
  minSampleSize: number
}

// --- Sprint 6: Smart / Bulk job import, discovery ---

export interface SmartImportPreview {
  company: string | null
  position: string | null
  location: string | null
  workMode: WorkMode | null
  employmentType: string | null
  seniority: string | null
  experienceRequirements: string | null
  deadline: string | null
  technicalRequirements: string[]
  source: string | null
  url: string | null
  fullText: string
  missingFields: string[]
  warnings: string[]
  duplicateJobId: number | null
  cached: boolean
  modelUsed: string
}

export interface BulkPreviewRow {
  rowNumber: number
  status: 'VALID' | 'INVALID' | 'DUPLICATE'
  company: string | null
  position: string | null
  location: string | null
  errors: string[]
  duplicateOf: string | null
}

export interface BulkPreview {
  totalRows: number
  validCount: number
  invalidCount: number
  duplicateCount: number
  rows: BulkPreviewRow[]
}

export interface BulkCommitResult {
  totalRows: number
  createdCount: number
  skippedDuplicateCount: number
  failedCount: number
  created: { rowNumber: number; id: number; company: string; position: string }[]
  skippedDuplicates: { rowNumber: number; company: string; position: string; reason: string }[]
  failed: { rowNumber: number; errors: string[] }[]
  analysisStarted: boolean
}

export interface DiscoveredJob {
  externalId: string | null
  company: string | null
  title: string | null
  location: string | null
  remote: boolean | null
  employmentType: string | null
  url: string | null
  description: string | null
  tags: string[]
  postedAt: string | null
}

export interface AnalysisHistoryEntry {
  analysisId: number
  jobPostingId: number
  company: string
  position: string
  technicalScore: number | null
  coverageRate: number | null
  outdated: boolean
  modelUsed: string
  createdAt: string
  saved: boolean
  /** Same key = versions of the same opportunity. */
  opportunityKey: string
}

export interface AnalyzeSelectedResult {
  requested: number
  succeeded: number
  failed: number
  results: { jobPostingId: number; success: boolean; error: string | null }[]
}

// --- Sprint 6: Market & skill gap, rejections, reports ---

export interface SkillDemand {
  name: string
  occurrenceCount: number
  frequencyPercent: number
  mandatoryCount: number
  preferredCount: number
  unspecifiedCount: number
  metCount: number
  partialCount: number
  missingCount: number
  unverifiedCount: number
  classification: 'MATCHED' | 'PARTIAL' | 'MISSING' | 'UNVERIFIED'
  userLevel: number | null
  skillId: number | null
  inInventory: boolean
  learningGoal: boolean
  priorityScore: number
}

export interface GroupComparison {
  label: string
  jobCount: number
  analyzedCount: number
  averageTechnicalScore: number | null
}

export interface SkillGap {
  coverage: {
    totalJobs: number
    analyzedJobs: number
    notAnalyzedJobs: number
    outdatedJobs: number
    unsavedAnalyzedJobs?: number
    coverageRate: number | null
    dataSource: string
  }
  skills: SkillDemand[]
  priorities: SkillDemand[]
  targetRole: {
    targetRole: string | null
    matchingJobs: number
    analyzedMatchingJobs: number
    averageTechnicalScore: number | null
    note: string | null
  }
  byPosition: GroupComparison[]
  bySeniority: GroupComparison[]
  insufficientData: boolean
  note: string | null
  disclaimer: string
}

export type RejectionReason =
  | 'INSUFFICIENT_EXPERIENCE'
  | 'TECHNICAL_SKILL_GAP'
  | 'LANGUAGE_REQUIREMENT'
  | 'SALARY_MISMATCH'
  | 'LOCATION_OR_WORK_MODEL'
  | 'EDUCATION_REQUIREMENT'
  | 'POSITION_CLOSED'
  | 'OTHER'
  | 'UNKNOWN'

export interface PossibleMismatch {
  name: string
  category: string
  count: number
  mandatoryCount: number
}

export interface RejectionAnalysis {
  submittedCount: number
  rejectedCount: number
  noResponseCount: number
  reasonNotRecordedCount: number
  statedReasons: { reason: RejectionReason; count: number }[]
  companyFeedback: {
    applicationId: number
    jobPostingId: number
    company: string
    position: string
    reason: RejectionReason | null
    feedback: string
  }[]
  possibleMismatches: PossibleMismatch[]
  rejectedWithAnalysisCount: number
  recurringSkillGaps: PossibleMismatch[]
  statedReasonsNote: string
  inferredNote: string
}

export interface ReportItem {
  title: string
  detail: string | null
  evidence: string | null
  basis?: 'JOB_DEMAND' | 'PROFILE' | null
}

export interface CareerReport {
  id: number
  generatedAt: string
  modelUsed: string
  promptVersion: string
  cached: boolean
  report: {
    currentCareerPosition: ReportItem | null
    strengths: ReportItem[]
    prioritySkillGaps: ReportItem[]
    recurringMandatoryRequirements: ReportItem[]
    suitableTargetRoles: ReportItem[]
    applicationStrategy: ReportItem[]
    learningPriorities: ReportItem[]
    nextActions: ReportItem[]
    dataLimitations: string[]
  }
  snapshot: {
    skillCount: number
    totalJobs: number
    analyzedJobs: number
    submittedApplications: number
    rejectedApplications: number
    interviewApplications: number
    offerApplications: number
    limitations: string[]
  }
  disclaimer: string
}

export interface CareerReportSummary {
  id: number
  generatedAt: string
  modelUsed: string
  analyzedJobs: number
  submittedApplications: number
}


// --- Unified AI Career Assistant (Sprint 7) ---

export interface OpportunityJob {
  id: number
  company: string
  position: string
  seniority: string | null
  location: string | null
  workMode: string | null
  url: string | null
  deadline: string | null
}

export interface OpportunityCvStrategy {
  currentCvFocus: string | null
  targetFocus: string | null
  needsTailoredCv: boolean
  recommendation: string
  experiencesToHighlight: { title: string; reason: string | null; evidence: string }[]
  professionalSummary: { current: string | null; suggested: string; rationale: string | null; evidence?: string | null } | null
  technicalSkillsChanges: { action: 'ADD_PROMINENTLY' | 'MOVE_UP' | 'MOVE_DOWN'; skill: string; rationale: string | null }[]
  wordingExamples: { current: string; suggested: string; rationale: string | null }[]
}

export interface OpportunityProject {
  projectId: number
  name: string
  relevance: string | null
  technologies: string[]
  contributionsToEmphasize: string[]
}

export interface OpportunityNetworkMatch {
  contactId: number
  fullName: string
  position: string | null
  company: string | null
  categories: string[]
  confidence: 'EXACT' | 'POSSIBLE'
}

export type OpportunityActionType =
  | 'REVISE_CV'
  | 'HIGHLIGHT_PROJECT'
  | 'STUDY_SKILL'
  | 'ADD_LEARNING_GOAL'
  | 'CONTACT_NETWORK'
  | 'OTHER'

export interface OpportunityAction {
  priority: Priority
  type: OpportunityActionType
  text: string
  skill: string | null
  contactId: number | null
  alreadyLearningGoal: boolean
}

export type ApplicationRecommendation = 'STRONG_MATCH' | 'CONSIDER_APPLYING' | 'REVIEW_REQUIREMENTS' | 'LOW_PRIORITY'

/** Deterministic compact decision: an application priority, not a hiring probability. */
export interface OpportunityDecision {
  recommendation: ApplicationRecommendation
  label: string
  reason: string
  mandatory: { total: number; met: number; partial: number; missing: number; unverified: number }
  strengths: string[]
  concerns: string[]
}

export interface Opportunity {
  job: OpportunityJob
  saved: boolean
  tracked: boolean
  decision: OpportunityDecision
  compatibility: JobAnalysis
  assessment: string | null
  cvStrategy: OpportunityCvStrategy
  projects: OpportunityProject[]
  network: { matches: OpportunityNetworkMatch[]; reminder: string | null; note: string | null }
  nextActions: OpportunityAction[]
  warnings: string[]
  meta: {
    cached: boolean
    modelUsed: string
    promptVersion: string
    inputTokens: number | null
    outputTokens: number | null
    latencyMs: number | null
    analyzedAt: string
    outdated: boolean
    /** Created under earlier analysis rules: kept as is, re-analysis is offered. */
    rulesOutdated: boolean
  }
  disclaimer: string
}

export interface CareerSkillFrequency {
  name: string
  jobCount: number
  percent: number
  mandatoryCount: number
  gapCount: number
  mandatoryGapCount: number
  userLevel: number | null
  skillId: number | null
  learningGoal: boolean
}

export interface CareerRecommendations {
  scope: {
    totalPostings: number
    analyzedPostings: number
    currentAnalyses: number
    outdatedExcluded: number
    duplicatesIgnored: number
    minimumRequired: number
    sufficient: boolean
    note: string | null
  }
  frequentSkills: CareerSkillFrequency[]
  recurringGaps: CareerSkillFrequency[]
  frequentlyUnmetMandatory: { name: string; category: string | null; jobCount: number; analyzedJobs: number }[]
  learningPriorities: {
    name: string
    skillId: number | null
    userLevel: number | null
    learningGoal: boolean
    jobCount: number
    analyzedJobs: number
    mandatoryCount: number
    rationale: string
  }[]
  targetRoles: {
    title: string
    jobCount: number
    averageTechnicalScore: number | null
    matchesProfileTarget: boolean
    examples: { jobPostingId: number; company: string }[]
  }[]
  disclaimer: string
}
