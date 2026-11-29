import { Link } from 'react-router'

import { formatReaderShortDate } from '../../../shared/lib/formatReaderDate'
import { modulePath, seriesPath } from '../../learning-navigation/learningRoutes'
import { readerPathOf } from '../../topic-browsing/model/topicContentGroups'
import { topicHomePath } from '../../topic-browsing/topicRoutes'
import { typeLabelOf } from '../model/searchQuery'
import type { SearchResult } from '../model/searchResponse'
import { Highlight } from './Highlight'
import { SearchTypeMark } from './SearchTypeMark'

/**
 * One result: its type, public parents, title, summary, date and Topics.
 * Results of four types sit in one list, so the type is said three ways:
 * a word, a picture of its own and a color. The title link covers the row.
 */
export function SearchResultEntry({ item, query }: { item: SearchResult; query: string }) {
  const path = readerPathOf(item)
  const isNews = item.type === 'news'
  // News shows when it was published. The other types show the last update.
  const date = isNews ? item.publishedAt : item.updatedAt
  const title = <Highlight query={query} text={item.title} />

  return (
    <li className="result-item" data-type={item.type}>
      <p className="result-type">
        <SearchTypeMark type={item.type} />
        {typeLabelOf(item.type)}
      </p>
      <div className="result-content">
        <ResultContext item={item} />
        <h3>{path === null ? title : <Link to={path}>{title}</Link>}</h3>
        <p className="result-summary">
          <Highlight query={query} text={item.summary} />
        </p>
        <div className="result-meta">
          <span>
            {isNews ? 'Xuất bản' : 'Cập nhật'} <time dateTime={date}>{formatReaderShortDate(date)}</time>
          </span>
          {item.topics.length > 0 && (
            <ul aria-label={`Chủ đề của ${item.title}`} className="result-topics">
              {item.topics.map((topic) => (
                <li key={topic.id}>
                  <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
                </li>
              ))}
            </ul>
          )}
        </div>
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
    <p className="context">
      <span className="context-label">{label}</span>
      {series !== null && <Link to={seriesPath(series.slug)}>{series.title}</Link>}
      {series !== null && module !== null && (
        <span aria-hidden="true" className="divider">
          ›
        </span>
      )}
      {module !== null && <Link to={modulePath(module.slug)}>{module.title}</Link>}
    </p>
  )
}
