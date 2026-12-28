import { z } from 'zod'

/** Server rule (docs/api/auth.md): customers may choose any password; 72 bytes is the most that can be hashed. */
export const passwordSchema = z
  .string()
  .refine((v) => v.trim().length > 0, 'Enter a password')
  .refine((v) => new TextEncoder().encode(v).length <= 72, 'Use at most 72 characters')
