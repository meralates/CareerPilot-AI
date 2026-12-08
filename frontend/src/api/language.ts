import { createCrudApi } from './crud'
import type { Language, LanguageInput } from './types'

export const languageApi = createCrudApi<Language, LanguageInput>('/api/languages')
