import { Link } from 'react-router'

import { articlePath } from '../../article-reading/articleRoutes'
import { TopicChips } from '../../topic-browsing/components/TopicChips'
import type { ArticleSummary } from '../model/articleCollection'

/** One standalone Article catalog row: title, summary and Topics. No order number, no hierarchy. */
export function StandaloneArticleEntry({
  article,
  headingLevel: Heading = 'h2',
}: {
  article: ArticleSummary
  headingLevel?: 'h2' | 'h3'
}) {
  return (
    <li className="reader-content-entry reader-catalog-row">
      <div className="reader-catalog-body">
        <Heading>
          <Link to={articlePath(article.slug)}>{article.title}</Link>
        </Heading>
        <p className="reader-content-summary">{article.summary}</p>
        <TopicChips topics={article.topics} label={`Chủ đề của ${article.title}`} />
      </div>
    </li>
  )
}
