import type { Audience } from '../types/catalog'

/** The Women / Men switch lives in the URL (`?for=men`); without it the shop shows everything. */
export const AUDIENCE_PARAM = 'for'

export const AUDIENCES: readonly { value: Audience; label: string }[] = [
  { value: 'women', label: 'Women' },
  { value: 'men', label: 'Men' },
]

export function parseAudience(value: string | null): Audience | undefined {
  return value === 'women' || value === 'men' ? value : undefined
}

/** Keeps the chosen audience on links to the home and shop pages; every other URL is returned unchanged. */
export function withAudience(url: string, audience: Audience | undefined): string {
  if (!audience || !/^\/(shop)?(\?|$)/.test(url)) return url
  const [path, query] = url.split('?')
  const params = new URLSearchParams(query)
  params.set(AUDIENCE_PARAM, audience)
  return `${path}?${params.toString()}`
}
