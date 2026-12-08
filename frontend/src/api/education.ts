import { createCrudApi } from './crud'
import type { Education, EducationInput } from './types'

export const educationApi = createCrudApi<Education, EducationInput>('/api/education')
