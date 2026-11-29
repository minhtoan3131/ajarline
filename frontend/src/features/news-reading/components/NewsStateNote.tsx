import type { ReactNode } from 'react'

/**
 * A failed or empty News page. News uses words only, with no drawn scene
 * (ajarline-kb ux/reader-foundation.md §7). A failed state is an alert.
 *
 * @param level 1 when the note is the whole page and so holds its only heading
 */
export function NewsStateNote({
  title,
  text,
  failed = false,
  level = 2,
  children,
}: {
  title: string
  text: string
  failed?: boolean
  level?: 1 | 2
  children: ReactNode
}) {
  const Heading = level === 1 ? 'h1' : 'h2'
  return (
    <section className="news-note" role={failed ? 'alert' : undefined}>
      <Heading>{title}</Heading>
      <p>{text}</p>
      {children}
    </section>
  )
}
