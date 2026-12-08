import { createCrudApi } from './crud'
import type { Certificate, CertificateInput } from './types'

export const certificateApi = createCrudApi<Certificate, CertificateInput>('/api/certificates')
