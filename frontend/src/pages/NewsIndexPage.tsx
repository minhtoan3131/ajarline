import '@fontsource/be-vietnam-pro/700.css'
import '@fontsource/be-vietnam-pro/800.css'

import { Link, useSearchParams } from 'react-router'

import { NewsPicture } from '../features/news-reading/components/NewsPicture'
import { NewsSearch } from '../features/news-reading/components/NewsSearch'
import { NewsStateNote } from '../features/news-reading/components/NewsStateNote'
import { NewsTopics } from '../features/news-reading/components/NewsTopics'
import type { NewsCollectionPage, NewsSummary } from '../features/news-reading/model/newsCollection'
import { newsIndexPath, newsPath } from '../features/news-reading/newsRoutes'
import { useNewsIndex, type NewsIndexState } from '../features/news-reading/useNewsIndex'
import type { PublicTopicRef } from '../features/topic-browsing/model/publicTopic'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import olderNewsPhoto from '../shared/assets/news-older.jpg'
import { formatReaderWeekdayDate, readerDateParts } from '../shared/lib/formatReaderDate'
import { pageFromQuery } from '../shared/lib/pageFromQuery'
import { Breadcrumbs } from '../shared/ui/Breadcrumbs'
import { Pagination } from '../shared/ui/Pagination'
import { ReaderPage } from '../shared/ui/ReaderPage'
import '../features/news-reading/components/news.css'
import './NewsIndexPage.css'

const INTRO_LEAD =
  'Thay đổi công nghệ đáng chú ý cho việc học và vận hành thực tế. Mỗi tin được Ajarline tóm tắt ngắn và dẫn về nguồn gốc để bạn tự kiểm chứng.'
/** Items in the grid under the lead on the first page: two rows of three. */
const TILE_COUNT = 6

/**
 * News Home. News is read by time, so the page is ordered by the day Ajarline
 * published each item, newest first, as the API sends it. The first page opens
 * like a front page: the newest item large, then the next six in a grid. Every
 * other item sits in a dated river, under its month, beside the Topics of the
 * page. The list comes one page at a time with no total, so there is no count.
 */
export function NewsIndexPage() {
  const [searchParams] = useSearchParams()
  const { state, retry } = useNewsIndex(pageFromQuery(searchParams.get('page')))
  const newest =
    state.status === 'found' && state.collection.page === 0 ? state.collection.items[0]?.publishedAt : undefined

  return (
    <ReaderPage width="full">
      <title>Tin công nghệ · Ajarline</title>
      <div className="reader-news reader-news-home">
        <NewsIntro newest={newest} />
        <NewsBody state={state} onRetry={retry} />
        <OlderNews />
      </div>
    </ReaderPage>
  )
}

function NewsIntro({ newest }: { newest?: string }) {
  return (
    <header className="intro">
      <div className="shell intro-grid">
        <div>
          <Breadcrumbs items={[{ label: 'Trang chủ', to: '/' }, { label: 'Tin công nghệ' }]} />
          <h1>Tin công nghệ</h1>
          <p className="lead">{INTRO_LEAD}</p>
          {newest && (
            <p className="freshness">
              <span aria-hidden="true" className="slit" />
              <span>
                Tin mới nhất đăng ngày <time dateTime={newest}>{formatReaderWeekdayDate(newest)}</time>
              </span>
            </p>
          )}
        </div>
        <NewsSearch
          name="Tìm trong tin công nghệ"
          placeholder="Ví dụ: Spring Boot"
          hint="Kết quả chỉ gồm tin. Ở trang Tìm kiếm, bỏ lọc để tìm cả bài viết và Series."
        />
      </div>
    </header>
  )
}

function NewsBody({ state, onRetry }: { state: NewsIndexState; onRetry: () => void }) {
  switch (state.status) {
    case 'loading':
      return <NewsSkeleton />
    case 'failed':
      return (
        <div className="news-state">
          <div className="shell">
            <NewsStateNote
              failed
              title="Không tải được danh sách tin"
              text="Có lỗi kết nối hoặc máy chủ. Thử tải lại; trong lúc chờ, ô “Tìm một tin cũ hơn” vẫn dùng được."
            >
              <button type="button" className="news-text-action" onClick={onRetry}>
                Thử lại
              </button>
            </NewsStateNote>
          </div>
        </div>
      )
    case 'found':
      return <NewsCollection collection={state.collection} />
  }
}

function NewsSkeleton() {
  return (
    <>
      <p className="visually-hidden" role="status">
        Đang tải danh sách tin…
      </p>
      <div aria-hidden="true" className="news-loading">
        <div className="shell">
          <div className="skeleton-hero">
            <div className="skeleton skeleton-picture" />
            <div>
              <div className="skeleton skeleton-label" />
              <div className="skeleton skeleton-title" />
              <div className="skeleton skeleton-line" />
              <div className="skeleton skeleton-line" />
            </div>
          </div>
          <ul className="tiles">
            {[0, 1, 2].map((index) => (
              <li key={index}>
                <div className="skeleton skeleton-picture" />
                <div className="skeleton skeleton-label" />
                <div className="skeleton skeleton-title" />
                <div className="skeleton skeleton-line" />
              </li>
            ))}
          </ul>
        </div>
      </div>
    </>
  )
}

function NewsCollection({ collection }: { collection: NewsCollectionPage }) {
  const { items, page, hasMore } = collection
  if (items.length === 0) {
    return (
      <div className="news-state">
        <div className="shell">
          {page === 0 ? (
            <NewsStateNote
              title="Chưa có tin nào được công khai"
              text="Tin đầu tiên sẽ xuất hiện ở đây. Trong lúc chờ, các chủ đề và Series vẫn đọc được."
            >
              <Link className="news-text-action" to="/topics">
                Xem các chủ đề
              </Link>
            </NewsStateNote>
          ) : (
            <NewsStateNote title="Trang này không còn nội dung" text="Danh sách tin đã hết trước trang này.">
              <Link className="news-text-action" to={newsIndexPath()}>
                Về trang đầu
              </Link>
            </NewsStateNote>
          )}
        </div>
      </div>
    )
  }
  const front = page === 0 ? items.slice(0, 1 + TILE_COUNT) : []
  const river = items.slice(front.length)
  const paged = page > 0 || hasMore

  return (
    <>
      {front.length > 0 && <LeadStory news={front[0]} />}
      {front.length > 1 && <Tiles items={front.slice(1)} />}
      {(river.length > 0 || paged) && (
        <div className="river-wrap">
          <div className="shell">
            {river.length > 0 && (
              <div className="section-head">
                <h2 id="news-river-title">{page === 0 ? 'Tin trước đó' : `Tin trang ${page + 1}`}</h2>
              </div>
            )}
            <div className="river-grid">
              <div className="river-main">
                {river.length > 0 && <NewsRiver items={river} />}
                <Pagination page={page} hasMore={hasMore} pathOf={newsIndexPath} />
              </div>
              {river.length > 0 && <PageTopics items={items} />}
            </div>
          </div>
        </div>
      )}
    </>
  )
}

/** The newest item, large. Size follows time only; there is no "featured" label. */
function LeadStory({ news }: { news: NewsSummary }) {
  return (
    <section aria-label="Tin mới nhất" className="hero">
      <div className="shell">
        <article className="story">
          <NewsPicture cover={news.cover} eager topics={news.topics} />
          <div>
            <NewsTags news={news} />
            <h2>
              <Link to={newsPath(news.slug)}>{news.title}</Link>
            </h2>
            <p className="summary">{news.summary}</p>
            <DateLine iso={news.publishedAt} />
          </div>
        </article>
      </div>
    </section>
  )
}

function Tiles({ items }: { items: NewsSummary[] }) {
  return (
    <section aria-labelledby="news-latest-title" className="latest">
      <div className="shell">
        <div className="section-head">
          <h2 id="news-latest-title">Mới đăng</h2>
        </div>
        <ul aria-label="Các tin mới khác" className="tiles">
          {items.map((news) => (
            <li key={news.id} className="story">
              <NewsPicture cover={news.cover} topics={news.topics} />
              <div>
                <NewsTags news={news} />
                <h3>
                  <Link to={newsPath(news.slug)}>{news.title}</Link>
                </h3>
                <p className="summary">{news.summary}</p>
                <DateLine iso={news.publishedAt} />
              </div>
            </li>
          ))}
        </ul>
      </div>
    </section>
  )
}

/** The other items, grouped by the month Ajarline published them. */
function NewsRiver({ items }: { items: NewsSummary[] }) {
  return (
    <section aria-labelledby="news-river-title" className="river">
      {monthGroupsOf(items).map((group) => (
        <section key={group.key} aria-labelledby={`month-${group.key}`} className="month">
          <h3 id={`month-${group.key}`} className="month-title">
            {group.label}
          </h3>
          <ul aria-label={`Các tin ${group.label.toLowerCase()}`} className="rows">
            {group.items.map((news) => (
              <li key={news.id} className="row story">
                <div>
                  <NewsTags news={news} />
                  <h4>
                    <Link to={newsPath(news.slug)}>{news.title}</Link>
                  </h4>
                  <p className="summary">{news.summary}</p>
                  <DateLine iso={news.publishedAt} />
                </div>
                <NewsPicture cover={news.cover} topics={news.topics} />
              </li>
            ))}
          </ul>
        </section>
      ))}
    </section>
  )
}

/** Every Topic of the items on this page, once each, as ways to read around one of them. */
function PageTopics({ items }: { items: NewsSummary[] }) {
  const topics = distinctTopicsOf(items)
  if (topics.length === 0) {
    return null
  }
  return (
    <aside aria-labelledby="news-topics-title" className="side">
      <h2 id="news-topics-title">Chủ đề trên trang này</h2>
      <ul>
        {topics.map((topic) => (
          <li key={topic.id}>
            <Link to={topicHomePath(topic.slug)}>
              <span>{topic.name}</span>
              <span aria-hidden="true">→</span>
            </Link>
          </li>
        ))}
      </ul>
      <p>Mỗi chủ đề gom mọi tin của nó, cùng bài viết và Series liên quan.</p>
    </aside>
  )
}

/**
 * The end of the page: the way to older items, and onward. Its picture is a
 * photo kept in the app (from Unsplash), so the page never calls another site.
 */
function OlderNews() {
  return (
    <section aria-labelledby="news-older-title" className="after">
      <div className="shell after-grid">
        <figure className="after-scene">
          <img
            alt="Chồng báo giấy xếp nghiêng, chụp cận gáy báo"
            decoding="async"
            height="733"
            loading="lazy"
            src={olderNewsPhoto}
            width="1100"
          />
          <figcaption>Ảnh: Unsplash</figcaption>
        </figure>
        <div>
          <h2 id="news-older-title">Tìm một tin cũ hơn</h2>
          <p>Gõ tên công nghệ hay sự kiện; trang Tìm kiếm mở sẵn bộ lọc Tin.</p>
          <NewsSearch name="Tìm tin cũ" placeholder="Ví dụ: PostgreSQL 18" hideLabel />
          <ul className="after-links">
            <li>
              <Link to="/topics">Tin theo chủ đề</Link>
            </li>
            <li>
              <Link to="/series">Học có thứ tự với Series</Link>
            </li>
          </ul>
        </div>
      </div>
    </section>
  )
}

function DateLine({ iso }: { iso: string }) {
  return (
    <p className="meta">
      <time dateTime={iso}>{formatReaderWeekdayDate(iso)}</time>
    </p>
  )
}

function NewsTags({ news }: { news: NewsSummary }) {
  return <NewsTopics topics={news.topics} label={`Chủ đề của ${news.title}`} />
}

function distinctTopicsOf(items: NewsSummary[]): PublicTopicRef[] {
  const byId = new Map<string, PublicTopicRef>()
  for (const topic of items.flatMap((news) => news.topics)) {
    byId.set(topic.id, topic)
  }
  return [...byId.values()]
}

interface MonthGroup {
  key: string
  label: string
  items: NewsSummary[]
}

/** Consecutive items of one month, in Vietnam time, keeping the API order. */
function monthGroupsOf(items: NewsSummary[]): MonthGroup[] {
  const groups: MonthGroup[] = []
  for (const news of items) {
    const { month, year } = readerDateParts(news.publishedAt)
    const key = `${year}-${month}`
    const last = groups.at(-1)
    if (last?.key === key) {
      last.items.push(news)
    } else {
      groups.push({ key, label: `Tháng ${Number(month)}, ${year}`, items: [news] })
    }
  }
  return groups
}
