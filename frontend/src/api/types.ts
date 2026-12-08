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
}

export interface ProfileUpdateInput {
  fullName: string
  targetPosition?: string | null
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
}

export interface SkillInput {
  name: string
  category?: string | null
  currentLevel: number
  targetLevel: number
  learningStatus: LearningStatus
  notes?: string | null
  learningGoal?: string | null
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
}

export interface JobPostingInput {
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

export interface StatusEvent {
  id: number
  status: ApplicationStatus
  eventAt: string
  notes: string | null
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
}

export interface MonthlyPlan {
  monthIndex: number
  objective: string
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
  targetRole: string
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
