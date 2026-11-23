import { Link, useSearchParams } from 'react-router'

import type { NewsCollectionPage, NewsSummary } from '../features/news-reading/model/newsCollection'
import { newsIndexPath, newsPath } from '../features/news-reading/newsRoutes'
import { useNewsIndex, type NewsIndexState } from '../features/news-reading/useNewsIndex'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { formatReaderShortDate } from '../shared/lib/formatReaderDate'
import { pageFromQuery } from '../shared/lib/pageFromQuery'
import { Pagination } from '../shared/ui/Pagination'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import './NewsIndexPage.css'

const INTRO_EYEBROW = 'Cập nhật / có chọn lọc'
const INTRO_LEAD =
  'Những thay đổi công nghệ đáng chú ý cho việc học và vận hành thực tế. Ajarline tóm tắt ngắn gọn, nêu rõ nguồn gốc để bạn tự kiểm chứng.'
const NOTE_LABEL = 'Cách đọc mục này'
const NOTE_TEXT = 'Quét nhanh các tín hiệu quan trọng, rồi mở bản tin để xem bối cảnh và lần về tài liệu gốc.'
const EDITORIAL_KICKER = 'Nhịp biên tập'
const EDITORIAL_TITLE = 'Ít tin hơn, nhưng mỗi tin phải đáng để dừng lại.'
const EDITORIAL_TEXT =
  'Không tối ưu cho số lượng. Mỗi cập nhật nên giúp bạn hiểu điều gì thay đổi, mức độ liên quan và nguồn để đọc tiếp.'
const NEWS_KIND = 'Tin'
const SEARCH_NOTE_LEAD = 'Không thấy tin bạn cần? Tìm theo từ khóa trong mọi nội dung công khai của Ajarline.'
/** Rows in the editorial note: the newest items of the first page. */
const EDITORIAL_ROWS = 3

type CardSize = 'featured' | 'small' | 'wide' | 'full'

/**
 * News Home. The list comes one page at a time with no total, so the page
 * shows no count and offers no local search or Topic filter. On the first
 * page the newest item gets the large card, with no "featured" label: the
 * large card is layout, not an editorial claim.
 */
export function NewsIndexPage() {
  const [searchParams] = useSearchParams()
  const { state, retry } = useNewsIndex(pageFromQuery(searchParams.get('page')))

  return (
    <ReaderPage width="full">
      <title>Tin công nghệ · Ajarline</title>
      <div className="reader-news-home">
        <NewsIntro />
        <section aria-labelledby="news-grid-title" className="news-home">
          <div className="shell">
            <h2 hidden id="news-grid-title">
              Các bản tin hiện có
            </h2>
            <NewsBody state={state} onRetry={retry} />
            <div className="bottom-note">
              <p>{SEARCH_NOTE_LEAD}</p>
              <Link to="/search">
                Tìm trong toàn bộ nội dung<span aria-hidden="true"> ↗</span>
              </Link>
            </div>
          </div>
        </section>
      </div>
    </ReaderPage>
  )
}

function NewsIntro() {
  return (
    <section aria-labelledby="news-index-title" className="intro">
      <div className="shell intro-grid">
        <div>
          <span className="eyebrow">{INTRO_EYEBROW}</span>
          <h1 id="news-index-title">Tin công nghệ</h1>
          <p>{INTRO_LEAD}</p>
        </div>
        <aside aria-label={NOTE_LABEL} className="intro-note">
          <span>{NOTE_LABEL}</span>
          <p>{NOTE_TEXT}</p>
        </aside>
      </div>
    </section>
  )
}

function NewsBody({ state, onRetry }: { state: NewsIndexState; onRetry: () => void }) {
  switch (state.status) {
    case 'loading':
      return (
        <div className="news-state">
          <ReaderStateBlock kind="loading" text="Đang tải danh sách tin…" compact />
        </div>
      )
    case 'failed':
      return (
        <div className="news-state">
          <ReaderStateBlock
            kind="error"
            text="Không tải được danh sách tin do lỗi kết nối hoặc máy chủ."
            onRetry={onRetry}
            compact
          />
        </div>
      )
    case 'found':
      return <NewsGrid collection={state.collection} />
  }
}

function NewsGrid({ collection }: { collection: NewsCollectionPage }) {
  const { items, page } = collection
  if (items.length === 0) {
    return (
      <div className="news-state">
        {page === 0 ? (
          <ReaderStateBlock kind="empty" text="Chưa có tin nào được công khai." compact />
        ) : (
          <ReaderStateBlock kind="empty" text="Trang này không còn nội dung." compact>
            <Link to={newsIndexPath()}>Về trang đầu</Link>
          </ReaderStateBlock>
        )}
      </div>
    )
  }
  const sizes = cardSizesOf(items.length, page === 0)
  return (
    <>
      <div className="grid">
        <ul aria-label="Các tin" className="news-list">
          {items.map((news, index) => (
            <NewsCard key={news.id} news={news} size={sizes[index]} />
          ))}
        </ul>
        {page === 0 && <EditorialNote items={items.slice(0, EDITORIAL_ROWS)} />}
      </div>
      <div className="news-end">
        <Pagination page={page} hasMore={collection.hasMore} pathOf={newsIndexPath} />
      </div>
    </>
  )
}

/**
 * Card sizes in API order. The first page opens with the large card. The rest
 * alternate a row of three small cards and a row of two wide cards; a last
 * row with fewer items stretches them so it has no hole.
 */
function cardSizesOf(count: number, opensWithFeatured: boolean): CardSize[] {
  const sizes: CardSize[] = opensWithFeatured ? ['featured'] : []
  let smallRow = true
  while (sizes.length < count) {
    const inRow = Math.min(smallRow ? 3 : 2, count - sizes.length)
    const size: CardSize = inRow === 1 ? 'full' : inRow === 2 ? 'wide' : 'small'
    sizes.push(...Array<CardSize>(inRow).fill(size))
    smallRow = !smallRow
  }
  return sizes
}

/** One News card: kind and Topics, publish date, title, summary, Topic links. No source: the list has none. */
function NewsCard({ news, size }: { news: NewsSummary; size: CardSize }) {
  const kind = [NEWS_KIND, ...news.topics.map((topic) => topic.name)].join(' / ')

  return (
    <li className={`card ${size}`}>
      <div>
        <div className="card-kicker">
          <span className="kind">{kind}</span>
          <time className="date" dateTime={news.publishedAt}>
            {formatReaderShortDate(news.publishedAt)}
          </time>
        </div>
        <h3>
          <Link to={newsPath(news.slug)}>{news.title}</Link>
        </h3>
        <p>{news.summary}</p>
        {news.topics.length > 0 && (
          <ul aria-label={`Chủ đề của ${news.title}`} className="topics">
            {news.topics.map((topic) => (
              <li key={topic.id}>
                <Link className="topic" to={topicHomePath(topic.slug)}>
                  {topic.name}
                </Link>
              </li>
            ))}
          </ul>
        )}
      </div>
      <div className="card-footer">
        <Link aria-label={`Đọc bản tin ${news.title}`} className="read-link" to={newsPath(news.slug)}>
          Đọc bản tin <span aria-hidden="true">↗</span>
        </Link>
      </div>
    </li>
  )
}

/** "Nhịp biên tập": a fixed note of Ajarline, with the dates and titles of the newest items. */
function EditorialNote({ items }: { items: NewsSummary[] }) {
  return (
    <aside aria-label="Ghi chú biên tập" className="card manifesto">
      <div className="manifesto-copy">
        <div className="card-kicker">
          <span className="kind">{EDITORIAL_KICKER}</span>
          <span className="date">Ajarline</span>
        </div>
        <h3>{EDITORIAL_TITLE}</h3>
        <p>{EDITORIAL_TEXT}</p>
      </div>
      <ul aria-label="Tin mới nhất" className="mini-list">
        {items.map((news) => (
          <li key={news.id} className="mini-row">
            <time dateTime={news.publishedAt}>{formatReaderShortDate(news.publishedAt).slice(0, 5)}</time>
            <span>{news.title}</span>
          </li>
        ))}
      </ul>
    </aside>
  )
}
