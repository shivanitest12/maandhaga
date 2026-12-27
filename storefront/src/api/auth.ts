import type { AuthResponse, SignupTokenResponse } from '../types/api'
import { api } from './client'

export interface SignupDetails {
  name: string
  email: string
  phone?: string
}

export const authApi = {
  login: (email: string, password: string) => api.post<AuthResponse>('/auth/login', { email, password }),
  /** Sign-up step 1: mail a 6-digit code to the address. */
  signupRequestOtp: (details: SignupDetails) => api.post<null>('/auth/signup/request-otp', details),
  /** Sign-up step 2: check the code, get the token for step 3. */
  signupVerifyOtp: (email: string, otp: string) => api.post<SignupTokenResponse>('/auth/signup/verify-otp', { email, otp }),
  /** Sign-up step 3: choose the password; creates the account and signs in. */
  signupComplete: (signupToken: string, password: string) => api.post<AuthResponse>('/auth/signup/complete', { signupToken, password }),
  logout: () => api.post<null>('/auth/logout'),
  forgotPassword: (email: string) => api.post<null>('/auth/forgot-password', { email }),
  resetPassword: (token: string, newPassword: string) => api.post<null>('/auth/reset-password', { token, newPassword }),
}
