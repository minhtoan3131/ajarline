export const NEWS_TYPE_LABEL = 'Tin'

/** Text label that says an item is News, not learning material. */
export function NewsTypeLabel() {
  return <span className="reader-type-label">{NEWS_TYPE_LABEL}</span>
}
