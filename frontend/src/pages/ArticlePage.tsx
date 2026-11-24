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
 * Article page, the one page of the Reader made for long reading. A short
 * head on the page background, then the Article on a white canvas with the
 * contents in a fixed column on the left. Nothing in the body competes with
 * the text: the only brand light is the mark of the section being read, in
 * the contents. Only data returned by the public API is shown. A standalone
 * Article has no path, no Module note and no previous/next area, not even an
 * empty one. The styles are in ArticlePage.css.
 */
function ArticleHome({ article }: { article: PublicArticle }) {
  const bodyRef = useRef<HTMLDivElement>(null)
  const context = articleContextOf(article)

  return (
    <div className="reader-article-home">
      <title>{`${article.title} · Ajarline`}</title>
      <header className="article-head">
        <div className="shell article-grid">
          <p className="type-label">Bài viết</p>
          <div className="head-main">
            {context !== null && <LearningPathLine context={context} />}
            <h1 id="article-title">{article.title}</h1>
            {article.summary && <p className="lead">{article.summary}</p>}
            <ArticleMeta article={article} />
            {article.topics.length > 0 && (
              <ul aria-label="Chủ đề của bài viết" className="topics">
                {article.topics.map((topic) => (
                  <li key={topic.id}>
                    <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>
      </header>
      <div className="reading-wrap">
        <div className="shell article-grid">
          <article aria-labelledby="article-title" className="canvas">
            {article.bodyMarkdown && (
              <div ref={bodyRef}>
                <MarkdownRenderer markdown={article.bodyMarkdown} linkBehavior="navigate" />
              </div>
            )}
            <SequenceNav previous={article.previousArticle} next={article.nextArticle} context={context} />
          </article>
          {/* After the Article in the DOM, so the contents read a drawn body; CSS puts it on the left. */}
          <aside aria-label="Cột bên bài viết" className="side">
            {article.bodyMarkdown && <ArticleToc bodyRef={bodyRef} bodyMarkdown={article.bodyMarkdown} />}
            {context !== null && <ModuleNote context={context} />}
          </aside>
        </div>
      </div>
    </div>
  )
}

/**
 * Where the Article sits: "Series / Module / Bài N", with the Article as the
 * current, unlinked last step. A hidden Series leaves no Series link and no
 * Module rank (B1, `articleContextOf`).
 */
function LearningPathLine({ context }: { context: ArticleLearningContext }) {
  const rank = [context.module.position === null ? null : `Module ${context.module.position}`, `Bài ${context.ownRank}`]
    .filter((part): part is string => part !== null)
    .join(' · ')

  return (
    <nav aria-label="Vị trí trong lộ trình học" className="trail">
      {context.series !== null && (
        <>
          <Link to={context.series.path}>{context.series.title}</Link>
          <span aria-hidden="true">/</span>
        </>
      )}
      <Link to={context.module.path}>{context.module.title}</Link>
      <span aria-hidden="true">/</span>
      <span aria-current="page">{rank}</span>
    </nav>
  )
}

/** Dates, then the person responsible for the content (static, from the editorial profile). */
function ArticleMeta({ article }: { article: PublicArticle }) {
  const published = formatReaderDate(article.publishedAt)
  const updated = formatReaderDate(article.updatedAt)

  return (
    <p className="byline">
      <span>
        {EDITORIAL_PROFILE.responsibilityLabel}: <strong>{EDITORIAL_PROFILE.displayName}</strong>
      </span>
      <span>
        Xuất bản <time dateTime={article.publishedAt}>{published}</time>
      </span>
      {updated !== published && (
        <span>
          Cập nhật <time dateTime={article.updatedAt}>{updated}</time>
        </span>
      )}
    </p>
  )
}

/**
 * The Module of the Article, under the contents, so its way back stays in
 * reach while reading. The Series line shows only when the Series is public.
 */
function ModuleNote({ context }: { context: ArticleLearningContext }) {
  return (
    <div className="module-note">
      <p className="side-title">Thuộc Module</p>
      <Link to={context.module.path}>{context.module.title}</Link>
      {context.series !== null && <p className="module-note-series">Trong lộ trình {context.series.title}.</p>}
    </div>
  )
}

interface SequenceNavProps {
  previous: ArticleSiblingRef | null
  next: ArticleSiblingRef | null
  context: ArticleLearningContext | null
}

/**
 * Previous and next Article of the same Module. On the last Article the
 * next place is the Module itself, so the reader is never left at a dead end.
 * No Module, no area.
 */
function SequenceNav({ previous, next, context }: SequenceNavProps) {
  if (context === null || (previous === null && next === null)) {
    return null
  }
  return (
    <nav aria-label="Bài trước và bài sau" className="sequence">
      {previous !== null && (
        <Link className="step prev" rel="prev" to={articlePath(previous.slug)}>
          <span className="step-label">
            <span aria-hidden="true">← </span>Bài trước
          </span>{' '}
          <span className="step-title">{previous.title}</span>
        </Link>
      )}
      {next !== null ? (
        <Link className="step next" rel="next" to={articlePath(next.slug)}>
          <span className="step-label">
            Tiếp theo<span aria-hidden="true"> →</span>
          </span>{' '}
          <span className="step-title">{next.title}</span>
        </Link>
      ) : (
        <Link className="step next" to={context.module.path}>
          <span className="step-label">Đây là bài cuối của Module</span>{' '}
          <span className="step-title">
            {context.module.title}
            <ArrowIcon />
          </span>
        </Link>
      )}
    </nav>
  )
}

/** The diagonal arrow of a link that opens a page, as on Series Home and Module Home. */
function ArrowIcon() {
  return (
    <svg aria-hidden="true" className="step-arrow" width="18" height="18" viewBox="0 0 18 18" fill="none">
      <path d="M5 13L13 5M6.5 5H13v6.5" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}
