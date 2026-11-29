import type { ReactNode } from 'react'

import { formatReaderWeekdayDate } from '../../../shared/lib/formatReaderDate'
import { ExternalLink } from '../../content-rendering/ExternalLink'
import { safeLinkHref } from '../../content-rendering/urlPolicy'
import type { NewsSource } from '../model/publicNews'

/**
 * Where a News item came from: the main way for the reader to check it. The
 * source name is a link only when its URL passes the URL policy. A URL that
 * does not pass is neither linked nor shown. The styles are in NewsPage.css.
 *
 * @param children facts about the Ajarline item, shown under the source
 */
export function NewsSourceBlock({ source, children }: { source: NewsSource; children?: ReactNode }) {
  const href = safeLinkHref(source.url)

  return (
    <section aria-labelledby="news-source-title" className="news-source">
      <h2 id="news-source-title">Nguồn gốc</h2>
      <p className="source-note">Ajarline tóm tắt tin này từ nguồn dưới đây. Đọc bản gốc để có đủ chi tiết.</p>
      <p className="source-name">{href === null ? source.name : <ExternalLink href={href}>{source.name}</ExternalLink>}</p>
      {href !== null && <p className="source-url">{href}</p>}
      {source.publishedAt !== null && (
        <p className="source-date">
          Nguồn đăng ngày <time dateTime={source.publishedAt}>{formatReaderWeekdayDate(source.publishedAt)}</time>
        </p>
      )}
      {href !== null && (
        <ExternalLink className="source-read" href={href}>
          Đọc bản gốc
        </ExternalLink>
      )}
      {children}
    </section>
  )
}
