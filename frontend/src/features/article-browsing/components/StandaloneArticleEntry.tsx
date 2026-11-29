import { Link } from 'react-router'

import { formatReaderShortDate } from '../../../shared/lib/formatReaderDate'
import { articlePath } from '../../article-reading/articleRoutes'
import { topicHomePath } from '../../topic-browsing/topicRoutes'
import type { ArticleSummary } from '../model/articleCollection'

/**
 * One standalone Article row: title, whole summary, then Topics and one date.
 * No order number, no hierarchy. The title link covers the row.
 */
export function StandaloneArticleEntry({ article }: { article: ArticleSummary }) {
  const edited = formatReaderShortDate(article.updatedAt) !== formatReaderShortDate(article.publishedAt)
  const date = edited ? article.updatedAt : article.publishedAt

  return (
    <li className="article-row">
      <h4>
        <Link to={articlePath(article.slug)}>{article.title}</Link>
      </h4>
      <p className="article-summary">{article.summary}</p>
      <div className="article-meta">
        {article.topics.length > 0 && (
          <ul aria-label={`Chủ đề của ${article.title}`}>
            {article.topics.map((topic) => (
              <li key={topic.id}>
                <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
              </li>
            ))}
          </ul>
        )}
        <span>
          {edited ? 'Cập nhật' : 'Đăng'} <time dateTime={date}>{formatReaderShortDate(date)}</time>
        </span>
      </div>
    </li>
  )
}
