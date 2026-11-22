import type { ReactNode } from 'react'
import { Link } from 'react-router'

interface ReaderShelfProps {
  /** Base of the heading id. The heading is `<id>-title`. */
  id: string
  title: string
  /** The link to the full list. It is left out when the shelf has no items. */
  action?: { to: string; label: string }
  children: ReactNode
}

/** One titled section of a page, with an optional link to the full list. */
export function ReaderShelf({ id, title, action, children }: ReaderShelfProps) {
  const titleId = `${id}-title`

  return (
    <section className="reader-shelf" aria-labelledby={titleId}>
      <header className="reader-shelf-header">
        <h2 id={titleId}>{title}</h2>
        {action !== undefined && (
          <Link to={action.to} className="reader-shelf-link">
            {action.label}
          </Link>
        )}
      </header>
      {children}
    </section>
  )
}
