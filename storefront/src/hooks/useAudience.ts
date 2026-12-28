import { useSearchParams } from 'react-router-dom'
import type { Audience } from '../types/catalog'
import { AUDIENCE_PARAM, parseAudience } from '../utils/audience'

export function useAudience(): Audience | undefined {
  const [params] = useSearchParams()
  return parseAudience(params.get(AUDIENCE_PARAM))
}
