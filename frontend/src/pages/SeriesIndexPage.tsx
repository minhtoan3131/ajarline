import { Link, useSearchParams } from 'react-router'

import { seriesIndexPath, seriesPath } from '../features/learning-navigation/learningRoutes'
import type { SeriesCollectionPage, SeriesSummary } from '../features/learning-navigation/model/seriesCollection'
import { useSeriesIndex, type SeriesIndexState } from '../features/learning-navigation/useSeriesIndex'
import { TopicChips } from '../features/topic-browsing/components/TopicChips'
import { illustrations } from '../shared/assets/illustrations'
import { formatReaderShortDate } from '../shared/lib/formatReaderDate'
import { pageFromQuery } from '../shared/lib/pageFromQuery'
import { ArrowRightIcon } from '../shared/ui/ArrowRightIcon'
import { FallbackCover } from '../shared/ui/FallbackCover'
import { Pagination } from '../shared/ui/Pagination'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import './SeriesIndexPage.css'

const INTRO_LEAD =
  'Mỗi Series là một mạch học có thứ tự về một chủ đề. Chọn một Series để xem các Module và bài viết bên trong.'

/** The three levels of learning content, from the widest to the smallest. */
const LEVELS = [
  { name: 'Series', picture: null, text: 'một mạch học trọn vẹn, đi từ nền tảng tới áp dụng' },
  { name: 'Module', picture: illustrations.spotModule, text: 'một chặng, gom các bài cùng mục tiêu' },
  { name: 'Bài viết', picture: illustrations.spotArticle, text: 'đọc lần lượt, hoặc mở thẳng bài bạn cần' },
]

/**
 * Series Index: what a Series is, beside the night path, then the catalog in
 * the server order (by title) as cards of the same size, so the order never
 * reads as a ranking. The list comes one page at a time with no total, so the
 * page shows no count and offers no local search, sort or Topic filter.
 */
export function SeriesIndexPage() {
  const [searchParams] = useSearchParams()
  const { state, retry } = useSeriesIndex(pageFromQuery(searchParams.get('page')))

  return (
    <ReaderPage width="full">
      <title>Series · Ajarline</title>
      <div className="reader-learning reader-series-hub">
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
        <OtherWays />
      </div>
    </ReaderPage>
  )
}

function SeriesHubIntro() {
  return (
    <section aria-labelledby="series-index-title" className="intro">
      <div className="shell intro-grid">
        <div>
          <p className="kicker slit">Học có thứ tự</p>
          <h1 id="series-index-title">Series</h1>
          <p className="lead">{INTRO_LEAD}</p>
          <aside aria-labelledby="series-levels-title" className="levels">
            <h2 id="series-levels-title">Một Series gồm những gì?</h2>
            <ol>
              {LEVELS.map((level) => (
                <li key={level.name}>
                  <span aria-hidden="true" className="level-mark">
                    {level.picture === null ? (
                      <span className="level-slit" />
                    ) : (
                      <img alt="" decoding="async" height="40" src={level.picture} width="40" />
                    )}
                  </span>
                  <span>
                    <b>{level.name}</b>
                    <span className="level-text">{level.text}</span>
                  </span>
                </li>
              ))}
            </ol>
          </aside>
        </div>
        <figure aria-hidden="true" className="intro-scene">
          <img alt="" decoding="async" fetchPriority="high" height="360" src={illustrations.pathNight} width="640" />
        </figure>
      </div>
    </section>
  )
}

/** The fork at the end of the page: one slit of light, two other ways in. */
function OtherWays() {
  return (
    <aside aria-label="Lối đi khác" className="after-catalog">
      <div className="shell">
        <ul className="fork">
          <li aria-hidden="true" className="fork-start">
            <span />
          </li>
          <li>
            <span aria-hidden="true" className="fork-dot" />
            <h2>Chưa biết chọn Series nào?</h2>
            <p>Bắt đầu từ một chủ đề, rồi xem Series, bài viết và tin cùng chủ đề đó.</p>
            <Link className="reader-more" to="/topics">
              Xem các chủ đề
            </Link>
          </li>
          <li>
            <span aria-hidden="true" className="fork-dot" />
            <h2>Cần tìm một vấn đề cụ thể?</h2>
            <p>Bạn không nhất thiết phải bắt đầu từ Series.</p>
            <Link className="reader-more" to="/search">
              Tìm nội dung trực tiếp
            </Link>
          </li>
        </ul>
      </div>
    </aside>
  )
}

function CatalogBody({ state, onRetry }: { state: SeriesIndexState; onRetry: () => void }) {
  switch (state.status) {
    case 'loading':
      return (
        <div className="catalog-state">
          <ReaderStateBlock kind="loading" text="Đang tải danh sách Series…" />
          <SkeletonCards />
        </div>
      )
    case 'failed':
      return (
        <div className="catalog-state">
          <ReaderStateBlock
            kind="error"
            text="Không tải được danh sách Series do lỗi kết nối hoặc máy chủ."
            onRetry={onRetry}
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
          <ReaderStateBlock kind="empty" text="Chưa có Series nào được công khai." />
        ) : (
          <ReaderStateBlock kind="empty" text="Trang này không còn nội dung.">
            <Link to={seriesIndexPath()}>Về trang đầu</Link>
          </ReaderStateBlock>
        )}
      </div>
    )
  }
  return (
    <>
      <ul aria-label="Các Series" className="series-grid">
        {collection.items.map((series) => (
          <SeriesCard key={series.id} series={series} />
        ))}
      </ul>
      <div className="catalog-end">
        <Pagination page={collection.page} hasMore={collection.hasMore} pathOf={seriesIndexPath} />
      </div>
    </>
  )
}

/**
 * One Series as a card. The title link covers the card; the Topic links sit on
 * the cover, above that link. The API has no cover picture, so the cover is
 * drawn from the first Topic.
 */
function SeriesCard({ series }: { series: SeriesSummary }) {
  return (
    <li className="scard">
      <FallbackCover topicSlug={series.topics[0]?.slug}>
        <TopicChips label={`Chủ đề của ${series.title}`} topics={series.topics} />
      </FallbackCover>
      <div className="scard-body">
        <h3>
          <Link to={seriesPath(series.slug)}>{series.title}</Link>
        </h3>
        <p className="scard-summary">{series.summary}</p>
        <p className="scard-foot">
          <span>
            Cập nhật <time dateTime={series.updatedAt}>{formatReaderShortDate(series.updatedAt)}</time>
          </span>
          <span aria-hidden="true" className="scard-go">
            Xem lộ trình
            <ArrowRightIcon />
          </span>
        </p>
      </div>
    </li>
  )
}

/** The shape of the cards while they load. The loading words are above it. */
function SkeletonCards() {
  return (
    <div aria-hidden="true" className="series-grid">
      {[1, 2, 3].map((card) => (
        <div className="skeleton-card" key={card}>
          <div className="skeleton skeleton-cover" />
          <div className="skeleton-body">
            <div className="skeleton skeleton-title" />
            <div className="skeleton skeleton-line" />
            <div className="skeleton skeleton-line" />
          </div>
        </div>
      ))}
    </div>
  )
}
