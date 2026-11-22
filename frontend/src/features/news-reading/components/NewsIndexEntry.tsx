import { Link } from 'react-router'

import { formatReaderDate } from '../../../shared/lib/formatReaderDate'
import { TopicChips } from '../../topic-browsing/components/TopicChips'
import type { NewsSummary } from '../model/newsCollection'
import { newsPath } from '../newsRoutes'
import { NewsTypeLabel } from './NewsTypeLabel'

/** One News card: type label, publish date, title, summary and Topics. No source, no badge. */
export function NewsIndexEntry({
  news,
  headingLevel: Heading = 'h2',
}: {
  news: NewsSummary
  headingLevel?: 'h2' | 'h3'
}) {
  return (
    <li className="reader-news-card">
      <div className="reader-news-card-kicker">
        <NewsTypeLabel />
        <p className="reader-news-card-date">
          Xuất bản <time dateTime={news.publishedAt}>{formatReaderDate(news.publishedAt)}</time>
        </p>
      </div>
      <Heading>
        <Link to={newsPath(news.slug)}>{news.title}</Link>
      </Heading>
      <p className="reader-content-summary">{news.summary}</p>
      <TopicChips topics={news.topics} label={`Chủ đề của ${news.title}`} />
    </li>
  )
}
