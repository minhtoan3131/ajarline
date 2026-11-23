import { Link } from 'react-router'

import { formatReaderShortDate } from '../../../shared/lib/formatReaderDate'
import { modulePath, seriesPath } from '../../learning-navigation/learningRoutes'
import { topicHomePath } from '../../topic-browsing/topicRoutes'
import { readerPathOf } from '../../topic-browsing/model/topicContentGroups'
import { typeLabelOf } from '../model/searchQuery'
import type { SearchResult } from '../model/searchResponse'

/** One row of the results: type, title, summary, public parents, Topics, date. */
export function SearchResultEntry({ item }: { item: SearchResult }) {
  const path = readerPathOf(item)
  const isNews = item.type === 'news'
  // News shows when it was published. The other types show the last update.
  const date = isNews ? item.publishedAt : item.updatedAt

  return (
    <li className="result-item" data-type={item.type}>
      <div className="result-type">
        <span aria-hidden="true" className="type-icon" />
        {typeLabelOf(item.type)}
      </div>
      <div className="result-content">
        <h3>{path === null ? item.title : <Link to={path}>{item.title}</Link>}</h3>
        <p>{item.summary}</p>
        <ResultContext item={item} />
        {item.topics.length > 0 && (
          <ul aria-label={`Chủ đề của ${item.title}`} className="topics">
            {item.topics.map((topic) => (
              <li key={topic.id}>
                <Link className="topic" to={topicHomePath(topic.slug)}>
                  {topic.name}
                </Link>
              </li>
            ))}
          </ul>
        )}
      </div>
      <div className="result-meta">
        <time dateTime={date}>{formatReaderShortDate(date)}</time>
        <span>{isNews ? 'Xuất bản' : 'Cập nhật'}</span>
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
    <div className="context">
      <span className="context-label">{label}</span>
      {series !== null && <Link to={seriesPath(series.slug)}>{series.title}</Link>}
      {series !== null && module !== null && (
        <span aria-hidden="true" className="divider-dot">
          ›
        </span>
      )}
      {module !== null && <Link to={modulePath(module.slug)}>{module.title}</Link>}
    </div>
  )
}
