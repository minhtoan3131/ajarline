import { Link } from 'react-router'

import { formatReaderDate } from '../../../shared/lib/formatReaderDate'
import { TopicChips } from '../../topic-browsing/components/TopicChips'
import { contextTrailOf, readerPathOf } from '../../topic-browsing/model/topicContentGroups'
import { typeLabelOf } from '../model/searchQuery'
import type { SearchResult } from '../model/searchResponse'

export function SearchResultEntry({ item }: { item: SearchResult }) {
  const path = readerPathOf(item)
  const trail = contextTrailOf(item)
  const isNews = item.type === 'news'
  // News shows when it was published. The other types show the last update.
  const date = isNews ? item.publishedAt : item.updatedAt

  return (
    <li className="reader-search-result" data-type={item.type}>
      <p className="reader-search-type">{typeLabelOf(item.type)}</p>
      <div className="reader-search-content">
        <h3>{path === null ? item.title : <Link to={path}>{item.title}</Link>}</h3>
        <p className="reader-search-summary">{item.summary}</p>
        {trail && <p className="reader-search-context">Trong {trail}</p>}
        <TopicChips topics={item.topics} label={`Chủ đề của ${item.title}`} />
      </div>
      <p className="reader-search-meta">
        <time dateTime={date}>{formatReaderDate(date)}</time>
        <span>{isNews ? 'Xuất bản' : 'Cập nhật'}</span>
      </p>
    </li>
  )
}
