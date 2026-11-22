import { useRef } from 'react'

import { TopicChips } from '../../topic-browsing/components/TopicChips'
import { MarkdownRenderer } from '../../content-rendering/MarkdownRenderer'
import { EDITORIAL_PROFILE } from '../../../shared/content/editorialProfile'
import { ReaderDates } from '../../../shared/ui/ReaderDates'
import type { PublicArticle } from '../model/publicArticle'
import { ArticleToc } from './ArticleToc'

/**
 * Reading view of one public Article.
 *
 * Only data returned by the public API is shown. A standalone Article has no
 * series, module or previous/next area at all, not even an empty one.
 * The table of contents stands beside the Article, after the body, so the
 * body is already in the page when the contents read it.
 */
export function PublicArticleView({ article }: { article: PublicArticle }) {
  const bodyRef = useRef<HTMLDivElement>(null)

  return (
    <div className="reader-article-layout">
      <article className="reader-article">
        <title>{`${article.title} · Ajarline`}</title>
        <header className="reader-article-header">
          <h1>{article.title}</h1>
          {article.summary && <p className="reader-article-summary">{article.summary}</p>}
          <ReaderDates publishedAt={article.publishedAt} updatedAt={article.updatedAt} />
          <p className="reader-attribution">
            {EDITORIAL_PROFILE.responsibilityLabel}: <strong>{EDITORIAL_PROFILE.displayName}</strong>
          </p>
          <TopicChips topics={article.topics} label="Chủ đề của bài viết" />
        </header>
        {article.bodyMarkdown && (
          <div ref={bodyRef} className="reader-article-body">
            <MarkdownRenderer markdown={article.bodyMarkdown} linkBehavior="navigate" />
          </div>
        )}
      </article>
      {article.bodyMarkdown && <ArticleToc bodyRef={bodyRef} bodyMarkdown={article.bodyMarkdown} />}
    </div>
  )
}
