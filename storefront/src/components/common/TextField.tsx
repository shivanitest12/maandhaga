import { useId, useState, type InputHTMLAttributes, type Ref } from 'react'
import { cn } from '../../utils/cn'
import { EyeIcon, EyeOffIcon } from './icons'

interface TextFieldProps extends InputHTMLAttributes<HTMLInputElement> {
  label: string
  error?: string
  hint?: string
  /** Extra classes for the <input> itself (`className` styles the wrapper). */
  inputClassName?: string
  ref?: Ref<HTMLInputElement>
}

/**
 * Labelled input with an inline error (`aria-invalid` + `aria-describedby`). Works with react-hook-form `register`.
 * Every `type="password"` field gets a show/hide button, so all password boxes of the shop behave the same.
 */
export function TextField({ label, error, hint, className, inputClassName, id: idProp, ref, ...input }: TextFieldProps) {
  const generated = useId()
  const id = idProp ?? generated
  const [revealed, setRevealed] = useState(false)
  const isPassword = input.type === 'password'
  const describedBy = [error ? `${id}-error` : null, hint ? `${id}-hint` : null].filter(Boolean).join(' ') || undefined
  const inputEl = (
    <input
      id={id}
      ref={ref}
      className={cn('field-input', isPassword && 'pr-12', inputClassName)}
      aria-invalid={error ? 'true' : undefined}
      aria-describedby={describedBy}
      {...input}
      type={isPassword && revealed ? 'text' : input.type}
    />
  )
  return (
    <div className={className}>
      <label htmlFor={id} className="field-label">
        {label}
      </label>
      {isPassword ? (
        <div className="relative">
          {inputEl}
          <button
            type="button"
            onClick={() => setRevealed((v) => !v)}
            aria-label={`${revealed ? 'Hide' : 'Show'} ${label.toLowerCase()}`}
            aria-pressed={revealed}
            data-testid={`toggle-${id}`}
            className="absolute inset-y-0 right-0 flex w-11 items-center justify-center text-muted hover:text-charcoal focus-visible:outline-2 focus-visible:outline-charcoal"
          >
            {revealed ? <EyeOffIcon size={20} /> : <EyeIcon size={20} />}
          </button>
        </div>
      ) : (
        inputEl
      )}
      {hint && !error ? (
        <p id={`${id}-hint`} className={cn('mt-1.5 text-xs text-muted')}>
          {hint}
        </p>
      ) : null}
      {error ? (
        <p id={`${id}-error`} className="field-error">
          {error}
        </p>
      ) : null}
    </div>
  )
}
