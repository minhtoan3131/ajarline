import { Link } from 'react-router'

import { formatReaderShortDate } from '../../../shared/lib/formatReaderDate'
import { ArrowRightIcon } from '../../../shared/ui/ArrowRightIcon'
import { FallbackCover } from '../../../shared/ui/FallbackCover'
import { TopicChips } from '../../topic-browsing/components/TopicChips'
import type { PublicTopicRef } from '../../topic-browsing/model/publicTopic'
import { seriesPath } from '../learningRoutes'
import type { SeriesSummary } from '../model/seriesCollection'
import './series-card.css'

type SeriesCardData = Pick<SeriesSummary, 'slug' | 'title' | 'summary' | 'updatedAt' | 'topics' | 'cover'>

/**
 * One Series as a card. The title link covers the card; the Topic links sit on
 * the cover, above that link. A Series with no cover of its own is drawn from
 * its first Topic.
 *
 * @param coverTopic Topic that picks the fallback cover, when `topics` leaves it out
 */
export function SeriesCard({ series, coverTopic }: { series: SeriesCardData; coverTopic?: PublicTopicRef }) {
  return (
    <li className="scard">
      <FallbackCover cover={series.cover} topic={coverTopic ?? series.topics[0]}>
        <TopicChips label={`Chủ đề của ${series.title}`} topics={series.topics} />
      </FallbackCover>
      <div className="scard-body">
        <h3>
          <Link to={seriesPath(series.slug)}>{series.title}</Link>
        </h3>
        <p className="scard-summary">{series.summary}</p>
        <p className="scard-foot">
          <span>
            Cập nhật <time dateTime={series.updatedAt}>{formatReaderShortDate(series.updatedAt)}</time>
          </span>
          <span aria-hidden="true" className="scard-go">
            Xem lộ trình
            <ArrowRightIcon />
          </span>
        </p>
      </div>
    </li>
  )
}
