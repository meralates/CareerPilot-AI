import { createCrudApi } from './crud'
import type { WorkExperience, WorkExperienceInput } from './types'

export const workExperienceApi = createCrudApi<WorkExperience, WorkExperienceInput>('/api/work-experience')
