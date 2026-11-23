import { Fragment } from 'react'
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
 * Module Home: intro, overview, the paper band of Articles, then a way back
 * to the Series. The path, the Series name and the way back show only when
 * the Series is public: a hidden Series leaves no trace.
 * The response has no position of the Module itself, so there is no
 * "Module 01" and no "next Module" (reference gap B1, Q7).
 * Class names follow the reference page; the styles are in ModulePage.css.
 */
function ModuleHome({ module }: { module: PublicModule }) {
  const series = module.series

  return (
    <div className="reader-module-home">
      <title>{`${module.title} · Ajarline`}</title>
      <div className="reading-shell">
        {series !== null && (
          <nav aria-label="Đường dẫn điều hướng" className="breadcrumb">
            <Link to="/">Trang chủ</Link>
            <span aria-hidden="true" className="sep">
              /
            </span>
            <Link to={seriesIndexPath()}>Series</Link>
            <span aria-hidden="true" className="sep">
              /
            </span>
            <Link to={seriesPath(series.slug)}>{series.title}</Link>
            <span aria-hidden="true" className="sep">
              /
            </span>
            <span aria-current="page">{module.title}</span>
          </nav>
        )}
        <section aria-labelledby="module-title" className="module-intro">
          <div className="eyebrow">{series === null ? 'Module' : `Module · ${series.title}`}</div>
          <h1 id="module-title">{module.title}</h1>
          <p className="intro-lead">{module.summary}</p>
          <ModuleMeta module={module} />
        </section>
      </div>
      <section aria-label="Giới thiệu Module" className="overview">
        <div className="reading-shell">
          <MarkdownRenderer markdown={module.overviewMarkdown} linkBehavior="navigate" />
        </div>
      </section>
      <section aria-labelledby="readings-heading" className="readings" id="articles">
        <div className="reading-shell">
          <div className="readings-head">
            <div>
              <h2 id="readings-heading">Các bài viết trong Module</h2>
              <p className="hint">Đọc theo thứ tự hoặc chọn đúng nội dung bạn đang cần.</p>
            </div>
            <span className="count">{twoDigits(module.articles.length)} BÀI</span>
          </div>
          <ol className="article-list">
            {module.articles.map((article) => (
              <ArticleRow key={article.id} article={article} />
            ))}
          </ol>
          <p className="readings-note">Đây là thứ tự đọc đề xuất; bạn có thể mở từng bài độc lập.</p>
        </div>
      </section>
      {series !== null && (
        <section aria-label="Quay lại Series" className="continue">
          <div className="reading-shell">
            <Link className="back-link" to={seriesPath(series.slug)}>
              <span aria-hidden="true">← </span>Trở về mục lục Series
            </Link>
          </div>
        </section>
      )}
    </div>
  )
}

/** Topics as links to their Topic Home, then the publish date and, when it is another day, the update date. */
function ModuleMeta({ module }: { module: PublicModule }) {
  const published = formatReaderShortDate(module.publishedAt)
  const updated = formatReaderShortDate(module.updatedAt)

  return (
    <div className="intro-meta">
      {module.topics.length > 0 && (
        <>
          <ul className="intro-topics" aria-label="Chủ đề của Module">
            {module.topics.map((topic, index) => (
              <Fragment key={topic.id}>
                {index > 0 && (
                  <li aria-hidden="true" className="topic-sep">
                    ·
                  </li>
                )}
                <li>
                  <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
                </li>
              </Fragment>
            ))}
          </ul>
          <span aria-hidden="true" className="dot" />
        </>
      )}
      <span>
        Xuất bản{' '}
        <b>
          <time dateTime={module.publishedAt}>{published}</time>
        </b>
      </span>
      {updated !== published && (
        <span>
          Cập nhật{' '}
          <b>
            <time dateTime={module.updatedAt}>{updated}</time>
          </b>
        </span>
      )}
    </div>
  )
}

/**
 * One Article of the Module. The whole row is the link; its name is the
 * title, and the summary describes it.
 */
function ArticleRow({ article }: { article: ModuleArticleItem }) {
  const titleId = `module-article-${article.id}-title`
  const summaryId = `module-article-${article.id}-summary`

  return (
    <li className="article">
      <Link
        className="article-link"
        to={articlePath(article.slug)}
        aria-labelledby={titleId}
        aria-describedby={summaryId}
      >
        <span aria-hidden="true" className="article-index">
          {twoDigits(article.position)}
        </span>
        <span className="article-copy">
          <strong className="article-title" id={titleId}>
            {article.title}
          </strong>
          <span className="article-description" id={summaryId}>
            {article.summary}
          </span>
        </span>
        <span aria-hidden="true" className="article-action">
          Đọc bài <span className="arrow">↗</span>
        </span>
      </Link>
    </li>
  )
}
