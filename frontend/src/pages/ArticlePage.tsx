import { useRef } from 'react'
import { Link, useParams } from 'react-router'

import { articlePath } from '../features/article-reading/articleRoutes'
import { ArticleToc } from '../features/article-reading/components/ArticleToc'
import type { ArticleSiblingRef, PublicArticle } from '../features/article-reading/model/publicArticle'
import { usePublicArticle } from '../features/article-reading/usePublicArticle'
import { MarkdownRenderer } from '../features/content-rendering/MarkdownRenderer'
import {
  articleContextOf,
  type ArticleLearningContext,
} from '../features/learning-navigation/model/articleLearningContext'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { EDITORIAL_PROFILE } from '../shared/content/editorialProfile'
import { formatReaderDate } from '../shared/lib/formatReaderDate'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import { NotFoundPage } from './NotFoundPage'
import './ArticlePage.css'

export function ArticlePage() {
  const { slug = '' } = useParams()
  const { state, retry } = usePublicArticle(slug)

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="article">
          <ReaderStateBlock kind="loading" text="Đang tải bài viết…" />
        </ReaderPage>
      )
    case 'not-found':
      return <NotFoundPage />
    case 'failed':
      return (
        <ReaderPage width="article">
          <ReaderStateBlock kind="error" text="Không tải được bài viết do lỗi kết nối hoặc máy chủ." onRetry={retry} />
        </ReaderPage>
      )
    case 'found':
      return (
        <ReaderPage width="full">
          <ArticleHome article={state.article} />
        </ReaderPage>
      )
  }
}

/**
 * Article page: intro, then the reading grid with the side column on the
 * left and the Article on paper. Only data returned by the public API is
 * shown. A standalone Article has no learning path, no "Đang học" note and
 * no previous/next area at all, not even an empty one.
 * Class names follow the reference page; the styles are in ArticlePage.css.
 */
function ArticleHome({ article }: { article: PublicArticle }) {
  const bodyRef = useRef<HTMLDivElement>(null)
  const context = articleContextOf(article)

  return (
    <div className="reader-article-home">
      <title>{`${article.title} · Ajarline`}</title>
      <section aria-labelledby="article-title" className="article-hero">
        <div className="shell article-head">
          <div className="kicker">
            <span aria-hidden="true" className="line" />
            <strong>Bài viết</strong>
            {article.topics.length > 0 && (
              <>
                <br />
                {article.topics.map((topic) => topic.name).join(' / ')}
              </>
            )}
          </div>
          <div>
            <h1 className="article-title" id="article-title">
              {article.title}
            </h1>
            {article.summary && <p className="article-lead">{article.summary}</p>}
            <div className="article-context">
              {context !== null && <LearningPathLine context={context} />}
              <ArticleMeta article={article} />
              {article.topics.length > 0 && (
                <ul aria-label="Chủ đề của bài viết" className="tags">
                  {article.topics.map((topic) => (
                    <li key={topic.id}>
                      <Link className="tag" to={topicHomePath(topic.slug)}>
                        {topic.name}
                      </Link>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </div>
        </div>
      </section>
      <div className="reading-wrap">
        <div className="shell reading-grid">
          <article aria-labelledby="article-title" className="article">
            {article.bodyMarkdown && (
              <div ref={bodyRef}>
                <MarkdownRenderer markdown={article.bodyMarkdown} linkBehavior="navigate" />
              </div>
            )}
            <SequenceNav previous={article.previousArticle} next={article.nextArticle} />
          </article>
          {/* After the Article in the DOM, so the contents read a drawn body; CSS puts it on the left. */}
          <aside aria-label="Cột bên bài viết" className="article-aside">
            {article.bodyMarkdown && <ArticleToc bodyRef={bodyRef} bodyMarkdown={article.bodyMarkdown} />}
            {context !== null && <StudyingNote context={context} />}
          </aside>
        </div>
      </div>
    </div>
  )
}

/**
 * "Trong lộ trình Series › Module", and the rank of this Article. A hidden
 * Series leaves no Series link and no Module rank (B1, `articleContextOf`).
 */
function LearningPathLine({ context }: { context: ArticleLearningContext }) {
  const rank = [context.module.position === null ? null : `Module ${context.module.position}`, `Bài ${context.ownRank}`]
    .filter((part): part is string => part !== null)
    .join(' · ')

  return (
    <nav aria-label="Vị trí trong lộ trình học" className="pathline">
      <span className="label">Trong lộ trình</span>
      {context.series !== null && (
        <>
          <Link to={context.series.path}>{context.series.title}</Link>
          <span aria-hidden="true" className="arrow">
            ›
          </span>
        </>
      )}
      <Link to={context.module.path}>{context.module.title}</Link>
      <span className="rank">{rank}</span>
    </nav>
  )
}

/** Dates, then the person responsible for the content (static, from the editorial profile). */
function ArticleMeta({ article }: { article: PublicArticle }) {
  const published = formatReaderDate(article.publishedAt)
  const updated = formatReaderDate(article.updatedAt)

  return (
    <div className="meta-row">
      <span>
        Xuất bản{' '}
        <strong>
          <time dateTime={article.publishedAt}>{published}</time>
        </strong>
      </span>
      {updated !== published && (
        <span>
          Cập nhật{' '}
          <strong>
            <time dateTime={article.updatedAt}>{updated}</time>
          </strong>
        </span>
      )}
      <span>
        {EDITORIAL_PROFILE.responsibilityLabel}: <strong>{EDITORIAL_PROFILE.displayName}</strong>
      </span>
    </div>
  )
}

/** "Đang học <Module>" under the contents. The Series line shows only when the Series is public. */
function StudyingNote({ context }: { context: ArticleLearningContext }) {
  return (
    <div className="aside-note">
      <span>Đang học</span>
      <b>{context.module.title}</b>
      {context.series !== null && <small>Phần này nằm trong lộ trình {context.series.title}.</small>}
    </div>
  )
}

/** Previous and next Article of the same Module. A missing side is left out; no Module, no area. */
function SequenceNav({ previous, next }: { previous: ArticleSiblingRef | null; next: ArticleSiblingRef | null }) {
  if (previous === null && next === null) {
    return null
  }
  return (
    <nav aria-label="Bài trước và bài sau" className="article-nav">
      {previous !== null && (
        <Link className="prev" rel="prev" to={articlePath(previous.slug)}>
          <span>
            <span aria-hidden="true">← </span>Bài trước
          </span>
          <b>{previous.title}</b>
        </Link>
      )}
      {next !== null && (
        <Link className="next" rel="next" to={articlePath(next.slug)}>
          <span>
            Tiếp theo<span aria-hidden="true"> →</span>
          </span>
          <b>{next.title}</b>
        </Link>
      )}
    </nav>
  )
}
