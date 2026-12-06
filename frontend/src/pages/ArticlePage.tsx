import { useRef } from 'react'
import { Link, useParams } from 'react-router'

import { standaloneIndexPath } from '../features/article-browsing/articleRoutes'
import { articlePath } from '../features/article-reading/articleRoutes'
import { ArticleToc } from '../features/article-reading/components/ArticleToc'
import type { PublicArticle } from '../features/article-reading/model/publicArticle'
import { usePublicArticle } from '../features/article-reading/usePublicArticle'
import { MarkdownRenderer } from '../features/content-rendering/MarkdownRenderer'
import {
  articleContextOf,
  type ArticleLearningContext,
} from '../features/learning-navigation/model/articleLearningContext'
import { TopicChips } from '../features/topic-browsing/components/TopicChips'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { illustrations } from '../shared/assets/illustrations'
import { EDITORIAL_PROFILE } from '../shared/content/editorialProfile'
import { Breadcrumbs, type Crumb } from '../shared/ui/Breadcrumbs'
import { PublishDates } from '../shared/ui/PublishDates'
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
 * Article page, the one page of the Reader made for long reading. The lamp
 * head with the record slip of the Article, then the text on white beside a
 * column with the contents; on a narrower window the contents become a bar
 * under the header. At the end, the Module as a short stretch of road. Only
 * data returned by the public API is shown. A standalone Article has no path,
 * no Module note and no previous/next area, only a line on where to read more.
 * The styles are in ArticlePage.css.
 */
function ArticleHome({ article }: { article: PublicArticle }) {
  const bodyRef = useRef<HTMLDivElement>(null)
  const context = articleContextOf(article)

  return (
    <div className="reader-learning reader-article-home">
      <title>{`${article.title} · Ajarline`}</title>
      <header className="article-head lamp-head">
        <div className="shell side-grid">
          <div>
            <p className="kicker">
              <img alt="" decoding="async" height="40" src={illustrations.spotArticle} width="40" />
              {kickerOf(context)}
            </p>
            {context !== null && <LearningPathLine context={context} />}
            <h1 id="article-title">{article.title}</h1>
            {article.summary && <p className="lead">{article.summary}</p>}
          </div>
          <ArticleSlip article={article} context={context} />
        </div>
      </header>
      <div className="reading-wrap">
        <div className="shell side-grid reading-grid">
          <article aria-labelledby="article-title" className="canvas">
            {article.bodyMarkdown && (
              <div ref={bodyRef}>
                <MarkdownRenderer markdown={article.bodyMarkdown} linkBehavior="navigate" media={article.media} />
              </div>
            )}
            {context === null ? <StandaloneClosing article={article} /> : <Onward article={article} context={context} />}
          </article>
          {/* After the Article in the DOM, so the contents read a drawn body; CSS places it. */}
          <aside aria-label="Cột bên bài viết" className="side">
            {article.bodyMarkdown && <ArticleToc bodyRef={bodyRef} bodyMarkdown={article.bodyMarkdown} />}
            {context !== null && <ModuleNote context={context} />}
          </aside>
        </div>
      </div>
    </div>
  )
}

function kickerOf(context: ArticleLearningContext | null): string {
  if (context === null) {
    return 'Bài viết độc lập'
  }
  return context.series === null ? 'Bài viết trong Module' : 'Bài viết trong Series'
}

/**
 * Where the Article sits: "Series / Module / Bài N", with the Article as the
 * current, unlinked last step. A hidden Series leaves no Series link (B1,
 * `articleContextOf`).
 */
function LearningPathLine({ context }: { context: ArticleLearningContext }) {
  const items: Crumb[] = [
    ...(context.series === null ? [] : [{ label: context.series.title, to: context.series.path }]),
    { label: context.module.title, to: context.module.path },
    { label: `Bài ${context.ownRank}` },
  ]
  return <Breadcrumbs items={items} label="Vị trí trong lộ trình học" />
}

/** "Module 3 · Bài 2". A hidden Series leaves no Module rank. */
function rankOf(context: ArticleLearningContext): string {
  const { position } = context.module
  return position === null ? `Bài ${context.ownRank}` : `Module ${position} · Bài ${context.ownRank}`
}

/**
 * The record slip: position, Topics, the person responsible for the content
 * (static, from the editorial profile) and the dates.
 */
function ArticleSlip({ article, context }: { article: PublicArticle; context: ArticleLearningContext | null }) {
  return (
    <aside aria-label="Thông tin bài viết" className="desk">
      <img
        alt=""
        className="desk-scene"
        decoding="async"
        fetchPriority="high"
        height="140"
        src={illustrations.articleHead}
        width="560"
      />
      <div className="slip">
        <p className="slip-title">Phiếu bài</p>
        <dl>
          {context !== null && (
            <>
              <dt>Vị trí</dt>
              <dd className="rank">{rankOf(context)}</dd>
            </>
          )}
          {article.topics.length > 0 && (
            <>
              <dt>Chủ đề</dt>
              <dd>
                <TopicChips label="Chủ đề của bài viết" topics={article.topics} />
              </dd>
            </>
          )}
          <dt>{EDITORIAL_PROFILE.responsibilityLabel}</dt>
          <dd>
            <strong>{EDITORIAL_PROFILE.displayName}</strong>
          </dd>
          <dt>Ngày</dt>
          <dd>
            <PublishDates publishedAt={article.publishedAt} updatedAt={article.updatedAt} />
          </dd>
        </dl>
      </div>
    </aside>
  )
}

/**
 * The Module of the Article, under the contents, so its way back stays in
 * reach while reading. The Series line shows only when the Series is public.
 */
function ModuleNote({ context }: { context: ArticleLearningContext }) {
  return (
    <div className="module-note">
      <div className="module-note-top">
        <img alt="" decoding="async" height="40" loading="lazy" src={illustrations.spotModule} width="40" />
        <div>
          <p className="side-title">Thuộc Module</p>
          <span className="rank">{rankOf(context)}</span>
        </div>
      </div>
      <Link to={context.module.path}>{context.module.title}</Link>
      {context.series !== null && <p className="module-note-series">Trong lộ trình {context.series.title}.</p>}
    </div>
  )
}

/**
 * The end of an Article in a Module: the previous Article, this one and the
 * next, as three stops. On the last Article the next place is the Module
 * itself, so the reader is never left at a dead end. A Module with one
 * Article has no road, only the way to the Module.
 */
function Onward({ article, context }: { article: PublicArticle; context: ArticleLearningContext }) {
  const { previousArticle: previous, nextArticle: next } = article

  return (
    <section aria-labelledby="onward-title" className="onward">
      <div className="onward-head">
        <div>
          <h2 id="onward-title">Đi tiếp trong Module</h2>
          {context.series !== null && (
            <p>
              Module {context.module.position} của lộ trình <Link to={context.series.path}>{context.series.title}</Link>
            </p>
          )}
        </div>
        <Link className="button-line" to={context.module.path}>
          <img alt="" decoding="async" height="32" loading="lazy" src={illustrations.spotModule} width="32" />
          Về Module
        </Link>
      </div>
      {(previous !== null || next !== null) && (
        <nav aria-label="Bài trước và bài sau" className="sequence">
          {previous !== null && (
            <Link className="step prev" rel="prev" to={articlePath(previous.slug)}>
              <StepIcon />
              <span className="step-text">
                <span className="step-label">
                  <span aria-hidden="true">← </span>Bài trước
                </span>{' '}
                <span className="step-title">{previous.title}</span>
              </span>
            </Link>
          )}
          <div aria-current="step" className="step here">
            <StepIcon />
            <span className="step-text">
              <span className="step-label">Bài đang đọc</span> <span className="step-title">{article.title}</span>
            </span>
          </div>
          {next !== null ? (
            <Link className="step next" rel="next" to={articlePath(next.slug)}>
              <StepIcon />
              <span className="step-text">
                <span className="step-label">
                  Tiếp theo<span aria-hidden="true"> →</span>
                </span>{' '}
                <span className="step-title">{next.title}</span>
              </span>
            </Link>
          ) : (
            <Link className="step next" to={context.module.path}>
              <StepIcon src={illustrations.spotModule} />
              <span className="step-text">
                <span className="step-label">Đây là bài cuối của Module</span>{' '}
                <span className="step-title">{context.module.title}</span>
              </span>
            </Link>
          )}
        </nav>
      )}
    </section>
  )
}

function StepIcon({ src = illustrations.spotArticle }: { src?: string }) {
  return (
    <span aria-hidden="true" className="step-icon">
      <img alt="" decoding="async" height="48" loading="lazy" src={src} width="48" />
    </span>
  )
}

/** A standalone Article ends with where to read more. */
function StandaloneClosing({ article }: { article: PublicArticle }) {
  const topic = article.topics[0]

  return (
    <div className="closing">
      <img alt="" decoding="async" height="48" loading="lazy" src={illustrations.spotArticle} width="48" />
      <p>
        Bài này đứng riêng, không thuộc Series nào. Đọc thêm ở{' '}
        <Link to={standaloneIndexPath()}>Bài viết độc lập</Link>
        {topic !== undefined && (
          <>
            {' '}
            hoặc chủ đề <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
          </>
        )}
        .
      </p>
    </div>
  )
}
