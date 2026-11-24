import { Link, useSearchParams } from 'react-router'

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

const INTRO_LEAD =
  'Mỗi Series là một mạch học có thứ tự về một chủ đề. Chọn một Series để xem các Module và bài viết bên trong.'

/** The three levels of learning content, from the widest to the smallest. */
const LEVELS = [
  { name: 'Series', text: 'một mạch học trọn vẹn, đi từ nền tảng tới áp dụng' },
  { name: 'Module', text: 'một chặng, gom các bài cùng mục tiêu' },
  { name: 'Bài viết', text: 'đọc lần lượt, hoặc mở thẳng bài bạn cần' },
]

/** First letter of a title, for the A–Z index in the left column. */
function initialOf(title: string): string {
  return title.trim().charAt(0).toLocaleUpperCase('vi')
}

/**
 * Series Hub: a short intro, then the catalog in the server order (by title).
 * The list comes one page at a time with no total, so the page shows no count
 * and offers no local search, sort or Topic filter.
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
            <div className="catalog-head">
              <h2 id="series-catalog-title">Các Series hiện có</h2>
              <p className="catalog-order">Xếp theo tên, A–Z</p>
            </div>
            <CatalogBody state={state} onRetry={retry} />
          </div>
        </section>
        <aside className="after-catalog" aria-label="Lối đi khác">
          <div className="shell after-grid">
            <div className="after-path">
              <h2>Chưa biết chọn Series nào?</h2>
              <p>Bắt đầu từ một chủ đề, rồi xem Series, bài viết và tin cùng chủ đề đó.</p>
              <Link to="/topics">Xem các chủ đề</Link>
            </div>
            <div className="after-path">
              <h2>Cần tìm một vấn đề cụ thể?</h2>
              <p>Bạn không nhất thiết phải bắt đầu từ Series.</p>
              <Link to="/search">Tìm nội dung trực tiếp</Link>
            </div>
          </div>
        </aside>
      </div>
    </ReaderPage>
  )
}

function SeriesHubIntro() {
  return (
    <section aria-labelledby="series-index-title" className="intro">
      <div className="shell intro-grid">
        <div className="intro-main">
          <h1 id="series-index-title">Series</h1>
          <p className="intro-lead">{INTRO_LEAD}</p>
        </div>
        <aside aria-labelledby="series-levels-title" className="intro-aside">
          <h2 id="series-levels-title">Một Series gồm những gì?</h2>
          <ol className="levels">
            {LEVELS.map((level) => (
              <li key={level.name}>
                <b>{level.name}</b>
                <span>{level.text}</span>
              </li>
            ))}
          </ol>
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
      <ul className="series-list" aria-label="Các Series">
        {collection.items.map((series, index) => {
          const initial = initialOf(series.title)
          const startsLetter = index === 0 || initialOf(collection.items[index - 1].title) !== initial
          return <SeriesItem key={series.id} series={series} letter={startsLetter ? initial : null} />
        })}
      </ul>
      <div className="catalog-end">
        <Pagination page={collection.page} hasMore={collection.hasMore} pathOf={seriesIndexPath} />
      </div>
    </>
  )
}

/**
 * One Series row. The title link covers the row; Topic links sit above it.
 * The letter shows only on the first Series of its letter, like a library index.
 */
function SeriesItem({ series, letter }: { series: SeriesSummary; letter: string | null }) {
  return (
    <li className={letter === null ? 'series-item' : 'series-item starts-letter'}>
      <span className="letter" aria-hidden="true">
        {letter}
      </span>
      <div className="series-body">
        <h3>
          <Link to={seriesPath(series.slug)}>{series.title}</Link>
        </h3>
        <p className="series-summary">{series.summary}</p>
        {series.topics.length > 0 && (
          <ul className="topics" aria-label={`Chủ đề của ${series.title}`}>
            {series.topics.map((topic) => (
              <li key={topic.id}>
                <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
              </li>
            ))}
          </ul>
        )}
      </div>
      <p className="series-meta">
        Cập nhật <time dateTime={series.updatedAt}>{formatReaderShortDate(series.updatedAt)}</time>
      </p>
      <span className="series-go" aria-hidden="true">
        <svg width="18" height="18" viewBox="0 0 18 18" fill="none">
          <path d="M3 9h12M10 4l5 5-5 5" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" />
        </svg>
      </span>
    </li>
  )
}
