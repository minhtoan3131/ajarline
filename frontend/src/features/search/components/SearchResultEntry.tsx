import { Link } from 'react-router'

import { formatReaderShortDate } from '../../../shared/lib/formatReaderDate'
import { modulePath, seriesPath } from '../../learning-navigation/learningRoutes'
import { TopicTags } from '../../topic-browsing/components/TopicTags'
import type { PublicContentType } from '../../topic-browsing/model/publicTopic'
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
        <TypeIcon type={item.type} />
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

/**
 * A shape per type, so the type never rests on color alone: a page for an
 * Article, stacked layers for a Module, stations on a line for a Series, a
 * dated sheet for News.
 */
function TypeIcon({ type }: { type: PublicContentType }) {
  const paths: Record<PublicContentType, string> = {
    article: 'M4.5 2.5h5l2.5 2.5v8.5h-7.5zM6.5 7.5h3.5M6.5 10h3.5',
    module: 'M2.5 5L8 2.5 13.5 5 8 7.5zM2.5 8L8 10.5 13.5 8M2.5 11L8 13.5 13.5 11',
    series: 'M3.5 4.5 8 8l4.5 3.5',
    news: 'M2.5 3.5h11v9h-11zM5 6.5h6M5 9h3.5',
  }
  return (
    <svg aria-hidden="true" className="type-icon" fill="none" height="16" viewBox="0 0 16 16" width="16">
      <path d={paths[type]} stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="1.6" />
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
