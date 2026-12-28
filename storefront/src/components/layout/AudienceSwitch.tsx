import { Link } from 'react-router-dom'
import { useAudience } from '../../hooks/useAudience'
import { AUDIENCES, withAudience } from '../../utils/audience'
import { cn } from '../../utils/cn'

/** Top row of the header. Clicking the selected tab again (or the logo) goes back to everything. */
export function AudienceSwitch() {
  const audience = useAudience()
  return (
    <nav aria-label="Shop for" className="border-b border-nude/60 bg-beige">
      <ul className="container-page flex justify-center gap-2">
        {AUDIENCES.map((a) => {
          const active = a.value === audience
          return (
            <li key={a.value}>
              <Link
                to={active ? '/' : withAudience('/', a.value)}
                aria-current={active ? 'true' : undefined}
                className={cn(
                  'block min-w-28 px-6 py-2.5 text-center text-xs uppercase tracking-[0.18em] transition-colors duration-200',
                  active ? 'bg-charcoal text-brand-white' : 'text-charcoal hover:bg-nude/50',
                )}
              >
                {a.label}
              </Link>
            </li>
          )
        })}
      </ul>
    </nav>
  )
}
