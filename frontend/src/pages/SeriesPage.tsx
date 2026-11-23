import { Link, useParams } from 'react-router'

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

/** Series Home: intro, overview, the Module accordion, then a way back to the Series list. */
function SeriesHome({ series }: { series: PublicSeries }) {
  const moduleCount = `${String(series.modules.length).padStart(2, '0')} Module`

  return (
    <div className="reader-series-home">
      <title>{`${series.title} · Ajarline`}</title>
      <div className="shell">
        <nav aria-label="Đường dẫn điều hướng" className="breadcrumb">
          <Link to="/">Trang chủ</Link>
          <span aria-hidden="true" className="separator">
            /
          </span>
          <Link to={seriesIndexPath()}>Series</Link>
          <span aria-hidden="true" className="separator">
            /
          </span>
          <span aria-current="page">{series.title}</span>
        </nav>
        <section aria-labelledby="series-title" className="intro">
          <div className="intro-grid">
            <div className="intro-main">
              <span className="eyebrow">Series / Lộ trình học</span>
              <h1 id="series-title">{series.title}</h1>
              <p className="intro-description">{series.summary}</p>
              {series.topics.length > 0 && (
                <ul className="intro-topics" aria-label="Chủ đề của Series">
                  {series.topics.map((topic) => (
                    <li key={topic.id}>
                      <Link className="topic" to={topicHomePath(topic.slug)}>
                        {topic.name}
                      </Link>
                    </li>
                  ))}
                </ul>
              )}
              <SeriesDates publishedAt={series.publishedAt} updatedAt={series.updatedAt} />
            </div>
            <aside aria-label="Tổng quan lộ trình" className="intro-note">
              <span className="eyebrow-small">Trong Series này</span>
              <strong>{moduleCount}</strong>
              <p>{NOTE_TEXT}</p>
              <a href="#modules">
                Xem mục lục Series <span aria-hidden="true">↓</span>
              </a>
            </aside>
          </div>
        </section>
        <section aria-label="Giới thiệu Series" className="overview">
          <MarkdownRenderer markdown={series.overviewMarkdown} linkBehavior="navigate" />
        </section>
        <SeriesModuleAccordion modules={series.modules} moduleCount={moduleCount} />
      </div>
      <aside aria-label="Quay lại thư viện" className="back-strip">
        <div className="shell back-strip-inner">
          <p>Muốn khám phá một lộ trình khác? Thư viện Series tập hợp các Series đang công khai.</p>
          <Link to={seriesIndexPath()}>Trở lại thư viện Series ↗</Link>
        </div>
      </aside>
    </div>
  )
}

/** Publish date and, when it is a different day, the update date. */
function SeriesDates({ publishedAt, updatedAt }: { publishedAt: string; updatedAt: string }) {
  const published = formatReaderShortDate(publishedAt)
  const updated = formatReaderShortDate(updatedAt)

  return (
    <div className="intro-meta">
      <span>
        Xuất bản{' '}
        <b>
          <time dateTime={publishedAt}>{published}</time>
        </b>
      </span>
      {updated !== published && (
        <span>
          Cập nhật{' '}
          <b>
            <time dateTime={updatedAt}>{updated}</time>
          </b>
        </span>
      )}
    </div>
  )
}
