import { createCrudApi } from './crud'
import type { Project, ProjectInput } from './types'

export const projectApi = createCrudApi<Project, ProjectInput>('/api/projects')
