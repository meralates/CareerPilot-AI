import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/features/auth/AuthContext'
import PasswordField from '@/features/auth/PasswordField'
import TextField from '@/features/auth/TextField'
import { ApiError } from '@/lib/apiClient'

interface FieldErrors {
  firstName?: string
  lastName?: string
  email?: string
  password?: string
  confirm?: string
}

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

/** İstemci tarafı doğrulama; kurallar backend ile aynıdır (backend yine de zorunlu doğrular). */
export function validateRegistration(
  v: { firstName: string; lastName: string; email: string; password: string; confirm: string },
): FieldErrors {
  const errors: FieldErrors = {}
  if (!v.firstName.trim()) errors.firstName = 'First name is required.'
  if (!v.lastName.trim()) errors.lastName = 'Last name is required.'
  if (!EMAIL_PATTERN.test(v.email.trim())) errors.email = 'Enter a valid email address.'
  if (v.password.length < 8) errors.password = 'Password must be at least 8 characters.'
  else if (!/[A-Za-z]/.test(v.password) || !/\d/.test(v.password))
    errors.password = 'Password must contain at least one letter and one number.'
  if (v.confirm !== v.password) errors.confirm = 'Passwords do not match.'
  return errors
}

export default function RegisterPage() {
  const { register } = useAuth()
  const navigate = useNavigate()
  const [firstName, setFirstName] = useState('')
  const [lastName, setLastName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [errors, setErrors] = useState<FieldErrors>({})
  const [formError, setFormError] = useState<string | null>(null)
  const [isSubmitting, setIsSubmitting] = useState(false)

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setFormError(null)
    const found = validateRegistration({ firstName, lastName, email, password, confirm })
    setErrors(found)
    if (Object.keys(found).length > 0) return
    setIsSubmitting(true)
    try {
      await register({ firstName: firstName.trim(), lastName: lastName.trim(), email: email.trim(), password })
      navigate('/', { replace: true })
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) {
        setErrors({ email: 'An account with this email already exists.' })
      } else {
        setFormError(err instanceof ApiError ? err.message : 'Could not create the account. Please try again.')
      }
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <div className="flex min-h-screen items-center justify-center bg-background px-4 py-8">
      <div className="w-full max-w-sm rounded-lg border border-border bg-card p-8 shadow-sm">
        <h1 className="text-xl font-semibold text-foreground">Create your account</h1>
        <p className="mt-1 text-sm text-muted-foreground">Your data stays private to your account.</p>

        <form onSubmit={handleSubmit} noValidate className="mt-6 space-y-4">
          <div className="grid grid-cols-2 gap-3">
            <TextField id="firstName" label="First name" autoComplete="given-name" value={firstName}
              onChange={setFirstName} error={errors.firstName} />
            <TextField id="lastName" label="Last name" autoComplete="family-name" value={lastName}
              onChange={setLastName} error={errors.lastName} />
          </div>
          <TextField id="email" label="Email" type="email" autoComplete="email" value={email} onChange={setEmail}
            error={errors.email} />
          <PasswordField id="password" label="Password" autoComplete="new-password" value={password}
            onChange={setPassword} error={errors.password} />
          <p className="-mt-2 text-xs text-muted-foreground">At least 8 characters, with a letter and a number.</p>
          <PasswordField id="confirm" label="Confirm password" autoComplete="new-password" value={confirm}
            onChange={setConfirm} error={errors.confirm} />

          {formError && (
            <p role="alert" className="text-sm text-destructive">
              {formError}
            </p>
          )}

          <Button type="submit" disabled={isSubmitting} className="w-full">
            {isSubmitting ? 'Creating account…' : 'Create account'}
          </Button>
        </form>

        <p className="mt-4 text-center text-sm text-muted-foreground">
          Already have an account?{' '}
          <Link to="/login" className="font-medium text-primary hover:underline">
            Sign in
          </Link>
        </p>
      </div>
    </div>
  )
}
