import { describe, expect, it } from 'vitest'
import { passwordSchema } from './passwordRules'

describe('passwordSchema', () => {
  it('accepts very simple passwords, but not blank or over-long ones', () => {
    for (const ok of ['1', 'abc', 'password']) expect(passwordSchema.safeParse(ok).success).toBe(true)
    for (const bad of ['', '   ', 'a'.repeat(73)]) expect(passwordSchema.safeParse(bad).success).toBe(false)
  })
})
