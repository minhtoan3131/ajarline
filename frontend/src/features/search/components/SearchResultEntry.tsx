import { Link } from 'react-router'

import { formatReaderShortDate } from '../../../shared/lib/formatReaderDate'
import { modulePath, seriesPath } from '../../learning-navigation/learningRoutes'
import { ContentTypeIcon } from '../../topic-browsing/components/ContentTypeIcon'
import { TopicTags } from '../../topic-browsing/components/TopicTags'
import { readerPathOf } from '../../topic-browsing/model/topicContentGroups'
import { typeLabelOf } from '../model/searchQuery'
import type { SearchResult } from '../model/searchResponse'

/**
 * One result: its type, title, summary, public parents, date and Topics.
 * Results of four types sit in one list, so the type is said three ways:
 * a word, an icon of its own shape and a color. The title link covers the row.
 */
export function SearchResultEntry({ item }: { item: SearchResult }) {
  const path = readerPathOf(item)
  const isNews = item.type === 'news'
  // News shows when it was published. The other types show the last update.
  const date = isNews ? item.publishedAt : item.updatedAt

  return (
    <li className="result-item" data-type={item.type}>
      <p className="result-type">
        <ContentTypeIcon type={item.type} className="type-icon" />
        {typeLabelOf(item.type)}
      </p>
      <div className="result-content">
        <h3>{path === null ? item.title : <Link to={path}>{item.title}</Link>}</h3>
        <p className="result-summary">{item.summary}</p>
        <div className="result-meta">
          <ResultContext item={item} />
          <span className="result-date">
            {isNews ? 'Xuất bản' : 'Cập nhật'} <time dateTime={date}>{formatReaderShortDate(date)}</time>
          </span>
        </div>
        <TopicTags topics={item.topics} label={`Chủ đề của ${item.title}`} />
      </div>
    </li>
  )
}

/**
 * The public parents of a result: "Thuộc Series" for a Module, "Trong
 * Series › Module" for an Article. A parent that is not public is null and
 * is left out; with no public parent there is no line.
 */
function ResultContext({ item }: { item: SearchResult }) {
  const { series, module } = item.context
  if (series === null && module === null) {
    return null
  }
  const label = item.type === 'module' ? 'Thuộc Series' : 'Trong'

  return (
    <span className="context">
      <span className="context-label">{label}</span>
      {series !== null && <Link to={seriesPath(series.slug)}>{series.title}</Link>}
      {series !== null && module !== null && (
        <span aria-hidden="true" className="divider">
          ›
        </span>
      )}
      {module !== null && <Link to={modulePath(module.slug)}>{module.title}</Link>}
    </span>
  )
}
