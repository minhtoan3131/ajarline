import type { ReactNode } from 'react'

/** Page types: a hub, a reading page, and a reading page with a side column. */
export type ReaderPageWidth = 'hub' | 'reading' | 'article'

/**
 * Frame of one Reader page. The page chooses its width, so the layout does not
 * need to know any route.
 */
export function ReaderPage({ width, children }: { width: ReaderPageWidth; children: ReactNode }) {
  return <div className={`reader-page reader-page-${width}`}>{children}</div>
}
