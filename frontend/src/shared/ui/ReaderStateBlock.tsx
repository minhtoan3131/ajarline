import type { ReactNode } from 'react'

type ReaderStateBlockProps = { compact?: boolean } & (
  | { kind: 'loading'; text: string }
  | { kind: 'error'; text: string; onRetry: () => void }
  | { kind: 'empty'; text: string; children?: ReactNode }
)

/**
 * Loading, failed and empty state of a Reader page. A failed state always has
 * a retry button. A compact block has less space around it, for one section of
 * a page.
 */
export function ReaderStateBlock(props: ReaderStateBlockProps) {
  const className = props.compact ? 'reader-state reader-state-compact' : 'reader-state'

  switch (props.kind) {
    case 'loading':
      return (
        <p className={className} role="status">
          {props.text}
        </p>
      )
    case 'error':
      return (
        <section className={className} role="alert">
          <p>{props.text}</p>
          <button type="button" className="reader-button" onClick={props.onRetry}>
            Thử lại
          </button>
        </section>
      )
    case 'empty':
      return (
        <section className={className}>
          <p>{props.text}</p>
          {props.children}
        </section>
      )
  }
}
