import { Fragment } from 'react'
import { Link } from 'react-router'

/** One step of the path. A step with no `to` is the current page. */
export interface Crumb {
  label: string
  to?: string
}

/** The path to the current page, from the Home page to the page itself. */
export function Breadcrumbs({ items, label = 'Đường dẫn điều hướng' }: { items: Crumb[]; label?: string }) {
  return (
    <nav aria-label={label} className="crumbs">
      {items.map((item, index) => (
        <Fragment key={item.label + index}>
          {index > 0 && <span aria-hidden="true">/</span>}
          {item.to === undefined ? (
            <span aria-current="page">{item.label}</span>
          ) : (
            <Link to={item.to}>{item.label}</Link>
          )}
        </Fragment>
      ))}
    </nav>
  )
}
