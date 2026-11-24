import { Link, useParams } from 'react-router'

import { articlePath } from '../features/article-reading/articleRoutes'
import { MarkdownRenderer } from '../features/content-rendering/MarkdownRenderer'
import { SeriesModuleAccordion } from '../features/learning-navigation/components/SeriesModuleAccordion'
import { seriesIndexPath } from '../features/learning-navigation/learningRoutes'
import type { PublicSeries } from '../features/learning-navigation/model/publicSeries'
import { usePublicSeries } from '../features/learning-navigation/usePublicSeries'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { formatReaderShortDate } from '../shared/lib/formatReaderDate'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import { NotFoundPage } from './NotFoundPage'
import './SeriesPage.css'

const NOTE_TEXT = 'Có thứ tự đề xuất, nhưng không bắt buộc học theo một tiến độ cố định.'

export function SeriesPage() {
  const { slug = '' } = useParams()
  const { state, retry } = usePublicSeries(slug)

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="hub">
          <ReaderStateBlock kind="loading" text="Đang tải Series…" />
        </ReaderPage>
      )
    case 'not-found':
      return <NotFoundPage />
    case 'failed':
      return (
        <ReaderPage width="hub">
          <ReaderStateBlock kind="error" text="Không tải được Series do lỗi kết nối hoặc máy chủ." onRetry={retry} />
        </ReaderPage>
      )
    case 'found':
      return (
        <ReaderPage width="full">
          <SeriesHome series={state.series} />
        </ReaderPage>
      )
  }
}

/**
 * Series Home: the Series head with a way to start, the overview, then the
 * Modules as stations on one route that ends with ways to go on.
 */
function SeriesHome({ series }: { series: PublicSeries }) {
  const firstModule = series.modules[0]
  const firstArticle = firstModule.articles[0]
  const articleCount = series.modules.reduce((sum, item) => sum + item.articles.length, 0)

  return (
    <div className="reader-series-home">
      <title>{`${series.title} · Ajarline`}</title>
      <header className="series-head">
        <div className="shell">
          <nav aria-label="Đường dẫn điều hướng" className="breadcrumbs">
            <Link to="/">Trang chủ</Link>
            <span aria-hidden="true">/</span>
            <Link to={seriesIndexPath()}>Series</Link>
            <span aria-hidden="true">/</span>
            <span aria-current="page">{series.title}</span>
          </nav>
          <div className="head-grid">
            <div className="head-main">
              <h1 id="series-title">{series.title}</h1>
              <p className="lead">{series.summary}</p>
              {series.topics.length > 0 && (
                <ul className="topics" aria-label="Chủ đề của Series">
                  {series.topics.map((topic) => (
                    <li key={topic.id}>
                      <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
                    </li>
                  ))}
                </ul>
              )}
              <SeriesDates publishedAt={series.publishedAt} updatedAt={series.updatedAt} />
            </div>
            <aside aria-labelledby="series-start-title" className="start-panel">
              <h2 id="series-start-title">Bắt đầu Series</h2>
              <p className="start-count">
                {series.modules.length} Module · {articleCount} bài viết
              </p>
              <p className="start-note">{NOTE_TEXT}</p>
              <Link
                className="start-button"
                to={articlePath(firstArticle.slug)}
                aria-label={`Đọc bài đầu tiên: ${firstArticle.title}`}
              >
                <span>Đọc bài đầu tiên</span>
                <svg aria-hidden="true" width="18" height="18" viewBox="0 0 18 18" fill="none">
                  <path
                    d="M3 9h12M10 4l5 5-5 5"
                    stroke="currentColor"
                    strokeWidth="1.6"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                  />
                </svg>
              </Link>
              <p className="start-hint">
                {firstArticle.title}, trong {firstModule.title}
              </p>
              <a className="start-route" href="#modules">
                Xem các Module
              </a>
            </aside>
          </div>
        </div>
      </header>
      <div className="series-body">
        <div className="shell">
          <section aria-label="Giới thiệu Series" className="overview">
            <MarkdownRenderer markdown={series.overviewMarkdown} linkBehavior="navigate" />
          </section>
          <SeriesModuleAccordion modules={series.modules} />
        </div>
      </div>
    </div>
  )
}

/** Publish date and, when it is a different day, the update date. */
function SeriesDates({ publishedAt, updatedAt }: { publishedAt: string; updatedAt: string }) {
  const published = formatReaderShortDate(publishedAt)
  const updated = formatReaderShortDate(updatedAt)

  return (
    <p className="dates">
      <span>
        Xuất bản <time dateTime={publishedAt}>{published}</time>
      </span>
      {updated !== published && (
        <span>
          Cập nhật <time dateTime={updatedAt}>{updated}</time>
        </span>
      )}
    </p>
  )
}
