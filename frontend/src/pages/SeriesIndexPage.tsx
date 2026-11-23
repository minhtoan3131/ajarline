import { Fragment } from 'react'
import { Link, useSearchParams } from 'react-router'

import { SERIES_PAGE_SIZE } from '../features/learning-navigation/api/publicLearningApi'
import { seriesIndexPath, seriesPath } from '../features/learning-navigation/learningRoutes'
import type { SeriesCollectionPage, SeriesSummary } from '../features/learning-navigation/model/seriesCollection'
import { useSeriesIndex, type SeriesIndexState } from '../features/learning-navigation/useSeriesIndex'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { formatReaderShortDate } from '../shared/lib/formatReaderDate'
import { pageFromQuery } from '../shared/lib/pageFromQuery'
import { Pagination } from '../shared/ui/Pagination'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import './SeriesIndexPage.css'

const INTRO_EYEBROW = 'Học / Theo cấu trúc'
const INTRO_LEAD =
  'Một chủ đề, một mạch học có thứ tự. Chọn Series bạn quan tâm để xem các Module và bài viết bên trong — không cần học theo một lịch cố định.'
const SIDE_LABEL = 'Series là gì?'
const READING_ROUTE = ['Series', 'Module', 'Bài viết']
const SIDE_TEXT =
  'Series giúp kết nối kiến thức liên quan thành lộ trình rõ ràng. Cấu trúc Module nằm trong trang của từng Series.'
const CATALOG_KICKER = 'Thư viện học liệu'
const CATALOG_TITLE = 'Các Series hiện có'
const CONTENT_KIND = 'Series · Học có cấu trúc'

/**
 * Series Hub. The list comes one page at a time with no total, so the page
 * shows no count and offers no local search, sort or Topic filter.
 */
export function SeriesIndexPage() {
  const [searchParams] = useSearchParams()
  const { state, retry } = useSeriesIndex(pageFromQuery(searchParams.get('page')))

  return (
    <ReaderPage width="full">
      <title>Series · Ajarline</title>
      <div className="reader-series-hub">
        <SeriesHubIntro />
        <section aria-labelledby="series-catalog-title" className="catalog">
          <div className="shell">
            <div className="catalog-header">
              <div className="catalog-title">
                <span className="catalog-kicker">{CATALOG_KICKER}</span>
                <h2 className="catalog-heading" id="series-catalog-title">
                  {CATALOG_TITLE}
                </h2>
              </div>
            </div>
            <CatalogBody state={state} onRetry={retry} />
          </div>
        </section>
        <div className="shell outro">
          <span>
            <b>Cần tìm một vấn đề cụ thể?</b> Bạn không nhất thiết phải bắt đầu từ Series.
          </span>
          <Link to="/search">Tìm nội dung trực tiếp ↗</Link>
        </div>
      </div>
    </ReaderPage>
  )
}

function SeriesHubIntro() {
  return (
    <section aria-labelledby="series-index-title" className="intro">
      <div className="shell intro-grid">
        <div>
          <span className="eyebrow">{INTRO_EYEBROW}</span>
          <h1 id="series-index-title">Series</h1>
          <p className="intro-lead">{INTRO_LEAD}</p>
        </div>
        <aside aria-label={SIDE_LABEL} className="intro-side">
          <span className="side-label">{SIDE_LABEL}</span>
          <div className="reading-route">
            {READING_ROUTE.map((step, index) => (
              <Fragment key={step}>
                {index > 0 && <i aria-hidden="true">→</i>}
                <b>{step}</b>
              </Fragment>
            ))}
          </div>
          <p>{SIDE_TEXT}</p>
        </aside>
      </div>
    </section>
  )
}

function CatalogBody({ state, onRetry }: { state: SeriesIndexState; onRetry: () => void }) {
  switch (state.status) {
    case 'loading':
      return (
        <div className="catalog-state">
          <ReaderStateBlock kind="loading" text="Đang tải danh sách Series…" compact />
        </div>
      )
    case 'failed':
      return (
        <div className="catalog-state">
          <ReaderStateBlock
            kind="error"
            text="Không tải được danh sách Series do lỗi kết nối hoặc máy chủ."
            onRetry={onRetry}
            compact
          />
        </div>
      )
    case 'found':
      return <SeriesCatalog collection={state.collection} />
  }
}

function SeriesCatalog({ collection }: { collection: SeriesCollectionPage }) {
  if (collection.items.length === 0) {
    return (
      <div className="catalog-state">
        {collection.page === 0 ? (
          <ReaderStateBlock kind="empty" text="Chưa có Series nào được công khai." compact />
        ) : (
          <ReaderStateBlock kind="empty" text="Trang này không còn nội dung." compact>
            <Link to={seriesIndexPath()}>Về trang đầu</Link>
          </ReaderStateBlock>
        )}
      </div>
    )
  }
  return (
    <>
      <ol className="series-list" aria-label="Các Series">
        {collection.items.map((series, index) => (
          <SeriesItem
            key={series.id}
            series={series}
            ordinal={collection.page * SERIES_PAGE_SIZE + index + 1}
          />
        ))}
      </ol>
      <div className="catalog-end">
        <Pagination page={collection.page} hasMore={collection.hasMore} pathOf={seriesIndexPath} />
      </div>
    </>
  )
}

/** One Series row: order number, title, summary, Topics and the update date. */
function SeriesItem({ series, ordinal }: { series: SeriesSummary; ordinal: number }) {
  return (
    <li className="series-item">
      <div className="ordinal" aria-hidden="true">
        <span>{String(ordinal).padStart(2, '0')}</span>
      </div>
      <div className="series-content">
        <div className="series-topline">
          <span className="content-kind">{CONTENT_KIND}</span>
        </div>
        <h3>
          <Link to={seriesPath(series.slug)}>
            {series.title}
            <span aria-hidden="true" className="title-arrow">
              ↗
            </span>
          </Link>
        </h3>
        <p>{series.summary}</p>
        {series.topics.length > 0 && (
          <ul className="topics" aria-label={`Chủ đề của ${series.title}`}>
            {series.topics.map((topic) => (
              <li key={topic.id}>
                <Link className="topic" to={topicHomePath(topic.slug)}>
                  {topic.name}
                </Link>
              </li>
            ))}
          </ul>
        )}
      </div>
      <div className="series-aside">
        <span className="aside-label">Cập nhật</span>{' '}
        <time dateTime={series.updatedAt}>{formatReaderShortDate(series.updatedAt)}</time>
        <span aria-hidden="true" className="aside-line" />
      </div>
    </li>
  )
}
