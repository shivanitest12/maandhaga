/** `GET /site/config` and `GET /home` of the mock (docs/api/cms.md, docs/api/catalog.md). */
import type { Audience, HomeData, HomeSection } from '../types/catalog'
import type { MenuLink, SiteConfig } from '../types/site'
import { COLLECTIONS, FESTIVE_BANNERS, HERO_BANNERS, MEN_HERO_BANNERS, PRODUCT_BY_ID, PRODUCTS, PROMO_BANNERS, TESTIMONIALS, audienceOf, type CatalogProduct } from './catalogData'
import { BUSINESS } from './pricing'
import { categoryNodes, productCard, type Stock } from './views'

const link = (label: string, url: string, openInNewTab = false): MenuLink => ({ label, url, openInNewTab })

export function siteConfig(): SiteConfig {
  return {
    brand: { name: 'MAANDHAGA', tagline: 'Elegance Woven in Tradition.', logoUrl: '/placeholders/logo.png', faviconUrl: '/placeholders/favicon.png' },
    theme: { colors: { white: '#FFFFFF', beige: '#F5F0E8', nude: '#D8C3B0', charcoal: '#252525', muted: '#777777' } },
    announcement: { enabled: true, text: 'Free shipping on orders above ₹1,999', link: '/shop' },
    menus: {
      HEADER: [
        link('New Arrivals', '/shop?sort=newest'),
        link('Kurtis', '/shop?category=kurtis'),
        link('Ethnic Suits', '/shop?category=ethnic-suits'),
        link('Sarees', '/shop?category=sarees'),
        link('Festive', '/shop?category=festive-collection'),
        link('Shop All', '/shop'),
      ],
      FOOTER_SHOP: [
        link('All Products', '/shop'),
        link('New Arrivals', '/shop?sort=newest'),
        link('Best Sellers', '/shop?sort=popular'),
        link('Dresses', '/shop?category=dresses'),
        link('Co-ord Sets', '/shop?category=co-ord-sets'),
      ],
      FOOTER_HELP: [
        link('Shipping Policy', '/pages/shipping-policy'),
        link('Return Policy', '/pages/return-policy'),
        link('My Orders', '/account/orders'),
        link('Contact Us', '/pages/contact'),
      ],
      FOOTER_COMPANY: [link('About Us', '/pages/about'), link('Privacy Policy', '/pages/privacy-policy'), link('Terms and Conditions', '/pages/terms')],
      SOCIAL: [link('Instagram', 'https://instagram.com/maandhaga', true), link('Pinterest', 'https://pinterest.com/maandhaga', true)],
    },
    contact: { email: 'hello@maandhaga.example', phone: '+91 98765 43210', address: '12 Weavers Lane, Jaipur, Rajasthan 302001' },
    social: { instagram: 'https://instagram.com/maandhaga', facebook: '', pinterest: 'https://pinterest.com/maandhaga', youtube: '', whatsapp: '' },
    seo: { defaultTitle: 'MAANDHAGA | Elegance Woven in Tradition', defaultDescription: 'Discover timeless Indian ethnic wear, thoughtfully curated for every occasion.' },
    newsletter: { title: 'Join the MAANDHAGA circle', subtitle: 'Be the first to know about new arrivals, festive edits and private sales.' },
    business: {
      cod: { enabled: BUSINESS.codEnabled, fee: BUSINESS.codFee, maxOrderAmount: BUSINESS.codMaxOrderAmount },
      shipping: { freeThreshold: BUSINESS.freeThreshold, flatRate: BUSINESS.flatRate },
      payments: { onlineEnabled: false },
      tax: { pricesInclusive: true, gstRatePercent: BUSINESS.gstRatePercent },
      returns: { windowDays: BUSINESS.returnsWindowDays },
    },
  }
}

/** Alternates the two lists, so the "everything" view shows women's and men's items side by side. */
function interleave<T>(a: T[], b: T[]): T[] {
  return Array.from({ length: Math.max(a.length, b.length) }, (_, i) => [a[i], b[i]])
    .flat()
    .filter((x) => x !== undefined)
}

export function homeData(stock: Stock, audience?: Audience): HomeData {
  /** One audience: its own items. No audience: both, mixed. */
  const pick = <T>(items: T[], of: (item: T) => Audience): T[] => {
    const women = items.filter((i) => of(i) === 'women')
    const men = items.filter((i) => of(i) === 'men')
    return audience === 'women' ? women : audience === 'men' ? men : interleave(women, men)
  }
  const ofProduct = (p: CatalogProduct) => audienceOf(p.categoryId)
  const bySold = (a: CatalogProduct, b: CatalogProduct) => b.soldCount - a.soldCount

  const newest = [...PRODUCTS].sort((a, b) => b.createdAt.localeCompare(a.createdAt))
  const flagged = [...newest.filter((p) => p.newArrival), ...newest.filter((p) => !p.newArrival)]
  const newArrivals = pick(flagged, ofProduct).slice(0, 8)
  const bestSellers = pick([...PRODUCTS].sort(bySold), ofProduct).slice(0, 8)
  const festive = pick(PRODUCTS.filter((p) => p.festive).sort(bySold), ofProduct).slice(0, 8)
  const collections = COLLECTIONS.filter((c) => !audience || ofProduct(PRODUCT_BY_ID.get(c.productIds[0])!) === audience)
  const heroBanners = audience === 'men' ? MEN_HERO_BANNERS : audience === 'women' ? HERO_BANNERS : [...HERO_BANNERS, ...MEN_HERO_BANNERS]
  // The festive banner and the testimonials are about women's wear, so the men's view leaves them out.
  const festiveBanners = audience === 'men' ? [] : FESTIVE_BANNERS

  const sections: HomeSection[] = [
    { key: 'categories', title: 'Shop by Category', subtitle: 'Find your perfect style', sortOrder: 10, config: { limit: 8 }, data: pick(categoryNodes(), (c) => c.audience ?? 'women') },
    { key: 'new_arrivals', title: 'New Arrivals', subtitle: 'Fresh from our latest collection', sortOrder: 20, config: { limit: 8 }, data: newArrivals.map((p) => productCard(p, stock)) },
    { key: 'best_sellers', title: 'Best Sellers', subtitle: 'Loved by our customers', sortOrder: 30, config: { limit: 8 }, data: bestSellers.map((p) => productCard(p, stock)) },
    {
      key: 'collections',
      title: 'Curated Collections',
      subtitle: 'Edits for every occasion',
      sortOrder: 40,
      config: { limit: 4 },
      data: collections.map((c) => ({
        id: c.id,
        name: c.name,
        slug: c.slug,
        description: c.description,
        imageUrl: c.imageUrl,
        products: c.productIds.map((id) => PRODUCT_BY_ID.get(id)!).slice(0, 8).map((p) => productCard(p, stock)),
      })),
    },
    {
      key: 'festive',
      title: 'Festive Edit',
      subtitle: 'Dressed for celebration',
      sortOrder: 50,
      config: { limit: 8 },
      data: { banners: festiveBanners, products: festive.map((p) => productCard(p, stock)) },
    },
    { key: 'testimonials', title: 'Words from Our Customers', subtitle: 'Stories from the MAANDHAGA circle', sortOrder: 60, config: { limit: 6 }, data: audience === 'men' ? [] : TESTIMONIALS },
    { key: 'newsletter', title: 'Stay in Touch', subtitle: 'Subscribe for new arrivals and offers', sortOrder: 70, config: {}, data: {} },
  ]
  return { heroBanners, festiveBanners, promoBanners: PROMO_BANNERS, sections }
}
