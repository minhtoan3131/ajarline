import type { ReactNode } from 'react'

interface ReaderPageHeaderProps {
  eyebrow?: string
  title: string
  /** Id of the h1. The page section uses it as its label. */
  titleId: string
  lead?: string
  /** Topics, dates and other small facts that follow the lead. */
  children?: ReactNode
}

/** Top of a Reader page: an optional eyebrow, the only h1, a lead and small facts. */
export function ReaderPageHeader({ eyebrow, title, titleId, lead, children }: ReaderPageHeaderProps) {
  return (
    <header className="reader-page-header">
      {eyebrow !== undefined && <p className="reader-eyebrow">{eyebrow}</p>}
      <h1 id={titleId}>{title}</h1>
      {lead !== undefined && <p className="reader-page-lead">{lead}</p>}
      {children}
    </header>
  )
}
