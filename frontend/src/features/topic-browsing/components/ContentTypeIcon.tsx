import type { PublicContentType } from '../model/publicTopic'

const PATHS: Record<PublicContentType, string> = {
  article: 'M4.5 2.5h5l2.5 2.5v8.5h-7.5zM6.5 7.5h3.5M6.5 10h3.5',
  module: 'M2.5 5L8 2.5 13.5 5 8 7.5zM2.5 8L8 10.5 13.5 8M2.5 11L8 13.5 13.5 11',
  series: 'M3.5 4.5 8 8l4.5 3.5',
  news: 'M2.5 3.5h11v9h-11zM5 6.5h6M5 9h3.5',
}

/**
 * A shape per content type, so a type never rests on color alone: a page for
 * an Article, stacked layers for a Module, stations on a line for a Series, a
 * dated sheet for News. Decorative: the type is always also said in words.
 */
export function ContentTypeIcon({ type, size = 16, className }: { type: PublicContentType; size?: number; className?: string }) {
  return (
    <svg aria-hidden="true" className={className} fill="none" height={size} viewBox="0 0 16 16" width={size}>
      <path d={PATHS[type]} stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="1.6" />
      {type === 'series' && (
        <>
          <circle cx="3.5" cy="4.5" r="1.4" fill="currentColor" />
          <circle cx="8" cy="8" r="1.4" fill="currentColor" />
          <circle cx="12.5" cy="11.5" r="1.4" fill="currentColor" />
        </>
      )}
    </svg>
  )
}
