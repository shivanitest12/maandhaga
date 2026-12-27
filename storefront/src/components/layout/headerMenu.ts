import { useEffect, useState } from 'react'
import { catalogApi } from '../../api/catalog'
import { useSiteConfig } from '../../app/siteConfigContext'
import { useAudience } from '../../hooks/useAudience'
import type { CategoryNode } from '../../types/catalog'
import type { MenuLink } from '../../types/site'
import { withAudience } from '../../utils/audience'

const link = (label: string, url: string): MenuLink => ({ label, url, openInNewTab: false })

/**
 * Header links for the chosen side. Women and "everything" use the CMS menu; the men's menu lists the men's
 * categories, so one added in the admin console appears by itself. Links keep the Women / Men choice.
 */
export function useHeaderMenu(): MenuLink[] {
  const { config } = useSiteConfig()
  const audience = useAudience()
  const [categories, setCategories] = useState<CategoryNode[]>([])

  useEffect(() => {
    if (audience !== 'men') return
    const controller = new AbortController()
    catalogApi.categories(controller.signal).then(
      (list) => {
        if (!controller.signal.aborted) setCategories(list)
      },
      () => undefined, // the menu still offers New Arrivals and Shop All
    )
    return () => controller.abort()
  }, [audience])

  const menu =
    audience === 'men'
      ? [
          link('New Arrivals', '/shop?sort=newest'),
          ...categories.filter((c) => c.audience === 'men').map((c) => link(c.name, `/shop?category=${encodeURIComponent(c.slug)}`)),
          link('Shop All', '/shop'),
        ]
      : config.menus.HEADER.length > 0
        ? config.menus.HEADER
        : [link('Shop', '/shop')]
  return menu.map((item) => ({ ...item, url: withAudience(item.url, audience) }))
}
