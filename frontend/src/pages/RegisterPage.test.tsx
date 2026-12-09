import { describe, expect, it } from 'vitest'
import { validateRegistration } from './RegisterPage'

const ok = { firstName: 'Ada', lastName: 'L', email: 'ada@example.com', password: 'Passw0rdOk', confirm: 'Passw0rdOk' }

describe('validateRegistration', () => {
  it('accepts a valid form', () => {
    expect(validateRegistration(ok)).toEqual({})
  })
  it('reports each invalid field with a clear message', () => {
    const errors = validateRegistration({ firstName: ' ', lastName: '', email: 'nope', password: 'short', confirm: 'x' })
    expect(errors.firstName).toMatch(/required/)
    expect(errors.lastName).toMatch(/required/)
    expect(errors.email).toMatch(/valid email/)
    expect(errors.password).toMatch(/at least 8/)
    expect(errors.confirm).toMatch(/do not match/)
  })
  it('requires a letter and a number', () => {
    expect(validateRegistration({ ...ok, password: 'onlyletters', confirm: 'onlyletters' }).password).toMatch(/letter and one number/)
    expect(validateRegistration({ ...ok, password: '12345678', confirm: '12345678' }).password).toMatch(/letter and one number/)
  })
})
