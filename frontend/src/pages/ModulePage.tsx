import { Link, useParams } from 'react-router'

import { articlePath } from '../features/article-reading/articleRoutes'
import { MarkdownRenderer } from '../features/content-rendering/MarkdownRenderer'
import { seriesIndexPath, seriesPath } from '../features/learning-navigation/learningRoutes'
import type { ModuleArticleItem, PublicModule } from '../features/learning-navigation/model/publicModule'
import { usePublicModule } from '../features/learning-navigation/usePublicModule'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { formatReaderShortDate } from '../shared/lib/formatReaderDate'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import { NotFoundPage } from './NotFoundPage'
import './ModulePage.css'

function twoDigits(value: number): string {
  return String(value).padStart(2, '0')
}

export function ModulePage() {
  const { slug = '' } = useParams()
  const { state, retry } = usePublicModule(slug)

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="reading">
          <ReaderStateBlock kind="loading" text="Đang tải Module…" />
        </ReaderPage>
      )
    case 'not-found':
      return <NotFoundPage />
    case 'failed':
      return (
        <ReaderPage width="reading">
          <ReaderStateBlock kind="error" text="Không tải được Module do lỗi kết nối hoặc máy chủ." onRetry={retry} />
        </ReaderPage>
      )
    case 'found':
      return (
        <ReaderPage width="full">
          <ModuleHome module={state.module} />
        </ReaderPage>
      )
  }
}

/**
 * Module Home: the head, then two columns: the Module overview on the left
 * (its context) and the Articles on the right (what to read). The path and the
 * way back show only when the Series is public: a hidden Series leaves no trace.
 * The response has no position of the Module itself, so there is no
 * "Module 01" and no "next Module" (reference gap B1, Q7).
 */
function ModuleHome({ module }: { module: PublicModule }) {
  const series = module.series

  return (
    <div className="reader-module-home">
      <title>{`${module.title} · Ajarline`}</title>
      <header className="module-head">
        <div className="shell">
          {series !== null && (
            <nav aria-label="Đường dẫn điều hướng" className="breadcrumbs">
              <Link to="/">Trang chủ</Link>
              <span aria-hidden="true">/</span>
              <Link to={seriesIndexPath()}>Series</Link>
              <span aria-hidden="true">/</span>
              <Link to={seriesPath(series.slug)}>{series.title}</Link>
              <span aria-hidden="true">/</span>
              <span aria-current="page">{module.title}</span>
            </nav>
          )}
          <h1 id="module-title">{module.title}</h1>
          <p className="lead">{module.summary}</p>
          <ModuleMeta module={module} />
        </div>
      </header>
      <div className="module-body">
        <div className="shell body-grid">
          <section aria-label="Giới thiệu Module" className="overview">
            <MarkdownRenderer markdown={module.overviewMarkdown} linkBehavior="navigate" />
          </section>
          <section aria-labelledby="readings-heading" className="readings" id="articles">
            <div className="readings-head">
              <h2 id="readings-heading">Các bài viết trong Module</h2>
              <p>
                {module.articles.length} bài, xếp theo thứ tự đọc đề xuất. Bạn có thể mở thẳng bài mình cần.
              </p>
            </div>
            <ol className="article-list">
              {module.articles.map((article) => (
                <ArticleRow key={article.id} article={article} />
              ))}
            </ol>
            {series !== null && (
              <div className="readings-end">
                <p>Các Module khác của Series này nằm trong mục lục Series.</p>
                <Link to={seriesPath(series.slug)}>Xem các Module khác</Link>
              </div>
            )}
          </section>
        </div>
      </div>
    </div>
  )
}

/** Topics as links to their Topic Home, then the publish date and, when it is another day, the update date. */
function ModuleMeta({ module }: { module: PublicModule }) {
  const published = formatReaderShortDate(module.publishedAt)
  const updated = formatReaderShortDate(module.updatedAt)

  return (
    <div className="meta">
      {module.topics.length > 0 && (
        <ul className="topics" aria-label="Chủ đề của Module">
          {module.topics.map((topic) => (
            <li key={topic.id}>
              <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
            </li>
          ))}
        </ul>
      )}
      <p className="dates">
        <span>
          Xuất bản <time dateTime={module.publishedAt}>{published}</time>
        </span>
        {updated !== published && (
          <span>
            Cập nhật <time dateTime={module.updatedAt}>{updated}</time>
          </span>
        )}
      </p>
    </div>
  )
}

/**
 * One Article of the Module. The title is the link and covers the row; the
 * summary describes it. The arrow says the row opens a page.
 */
function ArticleRow({ article }: { article: ModuleArticleItem }) {
  const summaryId = `module-article-${article.id}-summary`

  return (
    <li className="article">
      <span aria-hidden="true" className="article-index">
        {twoDigits(article.position)}
      </span>
      <div className="article-copy">
        <h3>
          <Link to={articlePath(article.slug)} aria-describedby={summaryId}>
            {article.title}
          </Link>
        </h3>
        <p id={summaryId}>{article.summary}</p>
      </div>
      <svg aria-hidden="true" className="article-arrow" width="18" height="18" viewBox="0 0 18 18" fill="none">
        <path d="M5 13L13 5M6.5 5H13v6.5" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" />
      </svg>
    </li>
  )
}
