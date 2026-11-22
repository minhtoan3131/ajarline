import { Link } from 'react-router'

import { formatReaderDate } from '../../../shared/lib/formatReaderDate'
import { TopicChips } from '../../topic-browsing/components/TopicChips'
import { seriesPath } from '../learningRoutes'
import type { SeriesSummary } from '../model/seriesCollection'

/**
 * One Series catalog row: order number when given, title, summary, Topics and
 * the update date. No count and no progress.
 */
export function SeriesIndexEntry({
  series,
  ordinal,
  headingLevel: Heading = 'h2',
}: {
  series: SeriesSummary
  ordinal?: number
  headingLevel?: 'h2' | 'h3'
}) {
  return (
    <li className="reader-content-entry reader-catalog-row">
      {ordinal !== undefined && (
        <span className="reader-catalog-ordinal" aria-hidden="true">
          {String(ordinal).padStart(2, '0')}
        </span>
      )}
      <div className="reader-catalog-body">
        <Heading>
          <Link to={seriesPath(series.slug)}>{series.title}</Link>
        </Heading>
        <p className="reader-content-summary">{series.summary}</p>
        <TopicChips topics={series.topics} label={`Chủ đề của ${series.title}`} />
      </div>
      <p className="reader-catalog-date">
        Cập nhật <time dateTime={series.updatedAt}>{formatReaderDate(series.updatedAt)}</time>
      </p>
    </li>
  )
}
