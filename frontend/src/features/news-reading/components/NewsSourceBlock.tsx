import { formatReaderDate } from '../../../shared/lib/formatReaderDate'
import { ExternalLink } from '../../content-rendering/ExternalLink'
import { safeLinkHref } from '../../content-rendering/urlPolicy'
import type { NewsSource } from '../model/publicNews'

/**
 * Where a News item came from, as the source strip of the News page. The
 * source name is a link only when its URL passes the URL policy. A URL that
 * does not pass is neither linked nor shown.
 */
export function NewsSourceBlock({ source }: { source: NewsSource }) {
  const href = safeLinkHref(source.url)

  return (
    <section aria-labelledby="news-source-title" className="source-strip">
      <h2 className="label" id="news-source-title">
        Nguồn gốc
      </h2>
      <div className="source-main">
        <b>{href === null ? source.name : <ExternalLink href={href}>{source.name}</ExternalLink>}</b>
        {href !== null && <span>{href}</span>}
      </div>
      {source.publishedAt !== null && (
        <p className="source-date">
          <span>Nguồn đăng</span> <time dateTime={source.publishedAt}>{formatReaderDate(source.publishedAt)}</time>
        </p>
      )}
    </section>
  )
}
