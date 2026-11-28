import type { ReactNode } from 'react'

import { illustrations } from '../assets/illustrations'

type ReaderStateBlockProps = { compact?: boolean } & (
  | { kind: 'loading'; text: string }
  | { kind: 'error'; text: string; onRetry: () => void }
  | { kind: 'empty'; text: string; children?: ReactNode }
)

/**
 * Loading, failed and empty state of a Reader page. A failed state always has
 * a retry button. A compact block is one section of a page: a note with a slit
 * on its left edge. A full one fills the page body with a scene of its own
 * (the scene is decoration; the words carry the state).
 */
export function ReaderStateBlock(props: ReaderStateBlockProps) {
  const className = props.compact ? 'reader-state reader-state-compact' : 'reader-state reader-state-scene'

  switch (props.kind) {
    case 'loading':
      return (
        <p className="reader-state reader-state-loading" role="status">
          {props.text}
        </p>
      )
    case 'error':
      return (
        <section className={className} role="alert">
          <div className="reader-state-copy">
            <p>{props.text}</p>
            <div className="reader-state-actions">
              <button type="button" className="reader-button reader-button-night" onClick={props.onRetry}>
                Thử lại
              </button>
            </div>
          </div>
          {!props.compact && <StateArt src={illustrations.stateError} />}
        </section>
      )
    case 'empty':
      return (
        <section className={className}>
          <div className="reader-state-copy">
            <p>{props.text}</p>
            {props.children}
          </div>
          {!props.compact && <StateArt src={illustrations.stateEmpty} />}
        </section>
      )
  }
}

function StateArt({ src }: { src: string }) {
  return (
    <figure aria-hidden="true" className="reader-state-art">
      <img alt="" decoding="async" height="240" src={src} width="360" />
    </figure>
  )
}
