import { zodResolver } from '@hookform/resolvers/zod'
import { useEffect, useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link, Navigate, useSearchParams } from 'react-router-dom'
import { z } from 'zod'
import { authApi, type SignupDetails } from '../../../api/auth'
import { ApiError } from '../../../api/client'
import { errorMessage, fieldErrorMap } from '../../../api/errors'
import { useAppDispatch, useAppSelector } from '../../../app/hooks'
import { ErrorBanner, SuccessBanner } from '../../../components/common/feedback'
import { TextField } from '../../../components/common/TextField'
import { safeNextPath } from '../../../utils/url'
import { AuthShell } from '../components/AuthShell'
import { passwordSchema } from '../passwordRules'
import { completeSignup, selectIsAuthenticated } from '../slice'

/** Seconds before "Send a new code" can be pressed again (the server enforces its own limit). */
const RESEND_SECONDS = 30

const detailsSchema = z.object({
  name: z.string().trim().min(2, 'Enter your full name').max(100, 'Name is too long'),
  email: z.string().trim().min(1, 'Enter your email address').email('Enter a valid email address'),
  phone: z
    .string()
    .trim()
    .refine((v) => v === '' || /^(?:\+?91|0)?[6-9]\d{9}$/.test(v.replace(/[\s-]/g, '')), 'Enter a valid 10-digit Indian mobile number'),
})
type DetailsValues = z.infer<typeof detailsSchema>

const codeSchema = z.object({ otp: z.string().trim().regex(/^\d{6}$/, 'Enter the 6-digit code from the email') })

const passwordsSchema = z
  .object({ password: passwordSchema, confirm: z.string().min(1, 'Confirm your password') })
  .refine((v) => v.password === v.confirm, { path: ['confirm'], message: 'The passwords do not match' })

function DetailsStep({ initial, onSent }: { initial: SignupDetails | null; onSent: (details: SignupDetails) => void }) {
  const [banner, setBanner] = useState<string | null>(null)
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<DetailsValues>({
    resolver: zodResolver(detailsSchema),
    defaultValues: { name: initial?.name ?? '', email: initial?.email ?? '', phone: initial?.phone ?? '' },
  })

  const onSubmit = handleSubmit(async (values) => {
    setBanner(null)
    const details = { ...values, phone: values.phone || undefined }
    try {
      await authApi.signupRequestOtp(details)
      onSent(details)
    } catch (e) {
      const fields = fieldErrorMap(e)
      let shown = false
      for (const field of ['name', 'email', 'phone'] as const) {
        if (fields[field]) {
          setError(field, { message: fields[field] })
          shown = true
        }
      }
      if (e instanceof ApiError && e.code === 'EMAIL_ALREADY_REGISTERED') {
        setError('email', { message: 'This email is already registered. Please sign in.' })
      } else if (e instanceof ApiError && e.code === 'PHONE_ALREADY_REGISTERED') {
        setError('phone', { message: 'This mobile number is already registered. Please sign in.' })
      } else if (!shown) setBanner(errorMessage(e, 'Could not send the code. Please try again.'))
    }
  })

  return (
    <form onSubmit={onSubmit} noValidate className="space-y-5">
      {banner ? <ErrorBanner message={banner} /> : null}
      <TextField label="Full name" autoComplete="name" error={errors.name?.message} {...register('name')} />
      <TextField label="Email" type="email" autoComplete="email" error={errors.email?.message} {...register('email')} />
      <TextField label="Mobile number (optional)" type="tel" autoComplete="tel" inputMode="tel" error={errors.phone?.message} {...register('phone')} />
      <button type="submit" disabled={isSubmitting} className="btn btn-primary w-full">
        {isSubmitting ? 'Sending code...' : 'Send verification code'}
      </button>
    </form>
  )
}

function CodeStep({ details, onVerified, onBack }: { details: SignupDetails; onVerified: (token: string) => void; onBack: () => void }) {
  const [banner, setBanner] = useState<string | null>(null)
  const [resent, setResent] = useState(false)
  const [wait, setWait] = useState(RESEND_SECONDS)
  const {
    register,
    handleSubmit,
    setError,
    resetField,
    formState: { errors, isSubmitting },
  } = useForm<{ otp: string }>({ resolver: zodResolver(codeSchema), defaultValues: { otp: '' } })

  useEffect(() => {
    if (wait <= 0) return
    const id = setTimeout(() => setWait((w) => w - 1), 1000)
    return () => clearTimeout(id)
  }, [wait])

  const onSubmit = handleSubmit(async ({ otp }) => {
    setBanner(null)
    try {
      const { signupToken } = await authApi.signupVerifyOtp(details.email, otp.trim())
      onVerified(signupToken)
    } catch (e) {
      if (e instanceof ApiError && e.code === 'INVALID_OTP') setError('otp', { message: e.message })
      else setBanner(errorMessage(e, 'Could not check the code. Please try again.'))
    }
  })

  const resend = async () => {
    setBanner(null)
    setResent(false)
    try {
      await authApi.signupRequestOtp(details)
      resetField('otp')
      setResent(true)
      setWait(RESEND_SECONDS)
    } catch (e) {
      setBanner(errorMessage(e, 'Could not send a new code. Please try again.'))
    }
  }

  return (
    <form onSubmit={onSubmit} noValidate className="space-y-5">
      {banner ? <ErrorBanner message={banner} /> : null}
      {resent ? <SuccessBanner>A new code is on its way. The earlier one no longer works.</SuccessBanner> : null}
      <p className="text-sm text-charcoal">
        We sent a 6-digit code to <strong>{details.email}</strong>. Check your spam folder if you cannot see it.
      </p>
      <TextField label="Verification code" inputMode="numeric" autoComplete="one-time-code" maxLength={6} error={errors.otp?.message} {...register('otp')} />
      <button type="submit" disabled={isSubmitting} className="btn btn-primary w-full">
        {isSubmitting ? 'Checking...' : 'Verify email'}
      </button>
      <div className="flex flex-wrap justify-between gap-3 text-sm">
        <button type="button" onClick={onBack} className="text-muted underline underline-offset-4 hover:text-charcoal">
          Change email
        </button>
        <button type="button" disabled={wait > 0} onClick={() => void resend()} className="text-muted underline underline-offset-4 hover:text-charcoal disabled:no-underline">
          {wait > 0 ? `Send a new code in ${wait}s` : 'Send a new code'}
        </button>
      </div>
    </form>
  )
}

function PasswordStep({ signupToken, onRestart }: { signupToken: string; onRestart: () => void }) {
  const dispatch = useAppDispatch()
  const [banner, setBanner] = useState<string | null>(null)
  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<{ password: string; confirm: string }>({ resolver: zodResolver(passwordsSchema), defaultValues: { password: '', confirm: '' } })

  const onSubmit = handleSubmit(async ({ password }) => {
    setBanner(null)
    const result = await dispatch(completeSignup({ signupToken, password }))
    if (completeSignup.rejected.match(result)) {
      const failure = result.payload
      const field = failure?.fieldErrors.find((f) => f.field === 'password')
      if (field) setError('password', { message: field.message })
      else if (failure?.code === 'INVALID_SIGNUP_TOKEN') onRestart()
      else setBanner(failure?.message ?? 'Could not create your account. Please try again.')
    }
    // On success the auth state flips and the page redirects to `next`.
  })

  return (
    <form onSubmit={onSubmit} noValidate className="space-y-5">
      {banner ? <ErrorBanner message={banner} /> : null}
      <SuccessBanner>Your email is verified.</SuccessBanner>
      <TextField
        label="Password"
        type="password"
        autoComplete="new-password"
        error={errors.password?.message}
        {...register('password')}
      />
      <TextField label="Confirm password" type="password" autoComplete="new-password" error={errors.confirm?.message} {...register('confirm')} />
      <button type="submit" disabled={isSubmitting} className="btn btn-primary w-full">
        {isSubmitting ? 'Creating account...' : 'Create account'}
      </button>
    </form>
  )
}

const SUBTITLES = [
  'Step 1 of 3: your details. We will email you a code.',
  'Step 2 of 3: enter the code.',
  'Step 3 of 3: choose a password.',
]

export default function RegisterPage() {
  const [params] = useSearchParams()
  const next = safeNextPath(params.get('next'))
  const authenticated = useAppSelector(selectIsAuthenticated)
  const [details, setDetails] = useState<SignupDetails | null>(null)
  const [step, setStep] = useState<0 | 1 | 2>(0)
  const [token, setToken] = useState('')
  const [expired, setExpired] = useState(false)

  if (authenticated) return <Navigate to={next} replace />

  const query = params.get('next') ? `?next=${encodeURIComponent(next)}` : ''
  return (
    <AuthShell
      title="Create account"
      subtitle={SUBTITLES[step]}
      footer={
        <>
          Already have an account?{' '}
          <Link to={`/login${query}`} className="text-charcoal underline underline-offset-4">
            Sign in
          </Link>
        </>
      }
    >
      {expired && step === 0 ? (
        <div className="mb-5">
          <ErrorBanner message="Your email verification has expired. Please ask for a new code." />
        </div>
      ) : null}
      {step === 0 || !details ? (
        <DetailsStep
          initial={details}
          onSent={(d) => {
            setDetails(d)
            setExpired(false)
            setStep(1)
          }}
        />
      ) : step === 1 ? (
        <CodeStep
          details={details}
          onBack={() => setStep(0)}
          onVerified={(t) => {
            setToken(t)
            setStep(2)
          }}
        />
      ) : (
        <PasswordStep
          signupToken={token}
          onRestart={() => {
            setExpired(true)
            setStep(0)
          }}
        />
      )}
    </AuthShell>
  )
}
