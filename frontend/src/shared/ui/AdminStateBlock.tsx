import type { ReactNode } from 'react'

type AdminStateBlockProps =
  | { kind: 'loading'; text: string }
  | { kind: 'error'; text: string; onRetry?: () => void }
  | { kind: 'empty'; text: string; children?: ReactNode }

/**
 * Loading, failed and empty state of one Admin screen.
 * The caller gives the text. A failed state has a retry button when it can be tried again.
 */
export function AdminStateBlock(props: AdminStateBlockProps) {
  switch (props.kind) {
    case 'loading':
      return (
        <p className="admin-state" role="status">
          {props.text}
        </p>
      )
    case 'error':
      return (
        <section className="admin-state admin-state-error" role="alert">
          <p>{props.text}</p>
          {props.onRetry !== undefined && (
            <div className="admin-state-actions">
              <button type="button" className="admin-button" onClick={props.onRetry}>
                Thử lại
              </button>
            </div>
          )}
        </section>
      )
    case 'empty':
      return (
        <section className="admin-state">
          <p>{props.text}</p>
          {props.children !== undefined && <div className="admin-state-actions">{props.children}</div>}
        </section>
      )
  }
}
