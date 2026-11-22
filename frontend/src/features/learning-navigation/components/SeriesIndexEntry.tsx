import { Link } from 'react-router'

import { TopicChips } from '../../topic-browsing/components/TopicChips'
import { seriesPath } from '../learningRoutes'
import type { SeriesSummary } from '../model/seriesCollection'

/** One Series row: title, summary and Topics. No count and no progress. */
export function SeriesIndexEntry({
  series,
  headingLevel: Heading = 'h2',
}: {
  series: SeriesSummary
  headingLevel?: 'h2' | 'h3'
}) {
  return (
    <li className="reader-content-entry">
      <Heading>
        <Link to={seriesPath(series.slug)}>{series.title}</Link>
      </Heading>
      <p className="reader-content-summary">{series.summary}</p>
      <TopicChips topics={series.topics} label={`Chủ đề của ${series.title}`} />
    </li>
  )
}
