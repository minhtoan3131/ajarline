import type { ReactNode } from 'react'

type ReaderStateBlockProps =
  | { kind: 'loading'; text: string }
  | { kind: 'error'; text: string; onRetry: () => void }
  | { kind: 'empty'; text: string; children?: ReactNode }

/** Loading, failed and empty state of a Reader page. A failed state always has a retry button. */
export function ReaderStateBlock(props: ReaderStateBlockProps) {
  switch (props.kind) {
    case 'loading':
      return (
        <p className="reader-state" role="status">
          {props.text}
        </p>
      )
    case 'error':
      return (
        <section className="reader-state" role="alert">
          <p>{props.text}</p>
          <button type="button" className="reader-button" onClick={props.onRetry}>
            Thử lại
          </button>
        </section>
      )
    case 'empty':
      return (
        <section className="reader-state">
          <p>{props.text}</p>
          {props.children}
        </section>
      )
  }
}
