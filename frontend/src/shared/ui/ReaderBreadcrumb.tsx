import { Link } from 'react-router'

/** One step of the path. The last item is the current page, so its path is not linked. */
export interface BreadcrumbItem {
  label: string
  path: string
}

/**
 * The path from a higher level to the current page. An empty list draws
 * nothing. The page decides which levels the reader may see.
 */
export function ReaderBreadcrumb({ items }: { items: BreadcrumbItem[] }) {
  if (items.length === 0) {
    return null
  }
  const lastIndex = items.length - 1

  return (
    <nav className="reader-breadcrumb" aria-label="Đường dẫn điều hướng">
      <ol>
        {items.map((item, index) => (
          <li key={item.path}>
            {index === lastIndex ? (
              <span aria-current="page">{item.label}</span>
            ) : (
              <Link to={item.path}>{item.label}</Link>
            )}
          </li>
        ))}
      </ol>
    </nav>
  )
}
