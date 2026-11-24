import { useState, type FormEvent, type ReactNode } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'

import type { NewsCollectionPage, NewsSummary } from '../features/news-reading/model/newsCollection'
import { newsIndexPath, newsPath } from '../features/news-reading/newsRoutes'
import { useNewsIndex, type NewsIndexState } from '../features/news-reading/useNewsIndex'
import { searchParamsOf } from '../features/search/model/searchQuery'
import { topicSwatchOf } from '../features/topic-browsing/model/topicSwatch'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { formatReaderShortDate, readerDateParts } from '../shared/lib/formatReaderDate'
import { pageFromQuery } from '../shared/lib/pageFromQuery'
import { Pagination } from '../shared/ui/Pagination'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import './NewsIndexPage.css'

const INTRO_LEAD =
  'Thay đổi công nghệ đáng chú ý cho việc học và vận hành thực tế. Mỗi tin được Ajarline tóm tắt ngắn và dẫn về nguồn gốc để bạn tự kiểm chứng.'
const SEARCH_PATH = '/search'
/** The Search filter that keeps only News. */
const NEWS_TYPE = 'news'
/** Items in columns under the lead on the first page: two rows of three. */
const BRIEF_COUNT = 6

/**
 * News Home. News is read by time, so the page is ordered and grouped by the
 * day Ajarline published each item, newest first, as the API sends it.
 * The first page opens like a front page: the newest item large, the next six
 * in columns. Every other item sits in a dated river, under its month.
 * The list comes one page at a time with no total, so the page shows no count.
 * Finding an older item goes through Search, filtered to News.
 */
export function NewsIndexPage() {
  const [searchParams] = useSearchParams()
  const { state, retry } = useNewsIndex(pageFromQuery(searchParams.get('page')))
  const newest =
    state.status === 'found' && state.collection.page === 0 ? state.collection.items[0]?.publishedAt : undefined

  return (
    <ReaderPage width="full">
      <title>Tin công nghệ · Ajarline</title>
      <div className="reader-news-home">
        <NewsIntro newest={newest} />
        <NewsBody state={state} onRetry={retry} />
      </div>
    </ReaderPage>
  )
}

function NewsIntro({ newest }: { newest?: string }) {
  return (
    <header className="intro">
      <div className="shell intro-grid">
        <div className="intro-copy">
          <h1 id="news-index-title">Tin công nghệ</h1>
          <p className="lead">{INTRO_LEAD}</p>
          {newest && (
            <p className="freshness">
              Tin mới nhất đăng ngày <time dateTime={newest}>{formatReaderShortDate(newest)}</time>
            </p>
          )}
        </div>
        <NewsSearch />
      </div>
    </header>
  )
}

/** Sends the words to Search with the News filter on. A blank text goes nowhere. */
function NewsSearch() {
  const navigate = useNavigate()
  const [text, setText] = useState('')

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const q = text.trim()
    if (q === '') {
      return
    }
    void navigate({ pathname: SEARCH_PATH, search: searchParamsOf({ q, typesParam: NEWS_TYPE }).toString() })
  }

  return (
    <form className="news-search" role="search" aria-label="Tìm trong tin công nghệ" onSubmit={submit}>
      <label htmlFor="news-search-input">Tìm một tin cũ hơn</label>
      <div className="news-search-row">
        <input
          id="news-search-input"
          type="search"
          name="q"
          placeholder="Ví dụ: Spring Boot"
          autoComplete="off"
          value={text}
          onChange={(event) => setText(event.target.value)}
        />
        <button type="submit">Tìm tin</button>
      </div>
      <p className="news-search-hint">Kết quả chỉ gồm tin. Ở trang Tìm kiếm, bỏ lọc để tìm cả bài viết và Series.</p>
    </form>
  )
}

function NewsBody({ state, onRetry }: { state: NewsIndexState; onRetry: () => void }) {
  switch (state.status) {
    case 'loading':
      return (
        <StateFrame>
          <ReaderStateBlock kind="loading" text="Đang tải danh sách tin…" compact />
        </StateFrame>
      )
    case 'failed':
      return (
        <StateFrame>
          <ReaderStateBlock
            kind="error"
            text="Không tải được danh sách tin do lỗi kết nối hoặc máy chủ."
            onRetry={onRetry}
            compact
          />
        </StateFrame>
      )
    case 'found':
      return <NewsCollection collection={state.collection} />
  }
}

function StateFrame({ children }: { children: ReactNode }) {
  return (
    <div className="news-state">
      <div className="shell">{children}</div>
    </div>
  )
}

function NewsCollection({ collection }: { collection: NewsCollectionPage }) {
  const { items, page } = collection
  if (items.length === 0) {
    return (
      <StateFrame>
        {page === 0 ? (
          <ReaderStateBlock kind="empty" text="Chưa có tin nào được công khai." compact />
        ) : (
          <ReaderStateBlock kind="empty" text="Trang này không còn nội dung." compact>
            <Link to={newsIndexPath()}>Về trang đầu</Link>
          </ReaderStateBlock>
        )}
      </StateFrame>
    )
  }
  const opensWithLatest = page === 0
  const latest = opensWithLatest ? items.slice(0, 1 + BRIEF_COUNT) : []
  const river = items.slice(latest.length)
  const paged = page > 0 || collection.hasMore

  return (
    <>
      {latest.length > 0 && <LatestBand lead={latest[0]} briefs={latest.slice(1)} />}
      {(river.length > 0 || paged) && (
        <div className="river-wrap">
          <div className="shell">
            {river.length > 0 && <NewsRiver items={river} />}
            {paged && (
              <div className="news-end">
                <Pagination page={page} hasMore={collection.hasMore} pathOf={newsIndexPath} />
              </div>
            )}
          </div>
        </div>
      )}
    </>
  )
}

/**
 * The first screen of News, set like a front page: the newest item in a
 * tinted block, then the next ones in columns divided by hairlines.
 * Size follows time only; there is no "featured" label.
 */
function LatestBand({ lead, briefs }: { lead: NewsSummary; briefs: NewsSummary[] }) {
  return (
    <section aria-labelledby="news-latest-title" className="latest">
      <div className="shell">
        <h2 id="news-latest-title" className="section-title">
          Mới đăng
        </h2>
        <article className="lead-story">
          <div className="lead-main">
            <TopicTags news={lead} />
            <h3>
              <Link to={newsPath(lead.slug)}>{lead.title}</Link>
            </h3>
          </div>
          <div className="lead-side">
            <p className="summary">{lead.summary}</p>
            <DateLine iso={lead.publishedAt} />
          </div>
        </article>
        {briefs.length > 0 && (
          <ul aria-label="Các tin mới khác" className="briefs">
            {briefs.map((news) => (
              <li key={news.id} className="brief">
                <TopicTags news={news} />
                <h3>
                  <Link to={newsPath(news.slug)}>{news.title}</Link>
                </h3>
                <p className="summary">{news.summary}</p>
                <DateLine iso={news.publishedAt} />
              </li>
            ))}
          </ul>
        )}
      </div>
    </section>
  )
}

/** The other items, grouped by the month Ajarline published them; each row keeps its own day. */
function NewsRiver({ items }: { items: NewsSummary[] }) {
  return (
    <section aria-labelledby="news-river-title" className="river">
      <h2 id="news-river-title" className="section-title">
        Tin trước đó
      </h2>
      {monthGroupsOf(items).map((group) => (
        <section key={group.key} aria-labelledby={`month-${group.key}`} className="month">
          <h3 id={`month-${group.key}`} className="month-title">
            {group.label}
          </h3>
          <ul aria-label={`Các tin ${group.label.toLowerCase()}`} className="rows">
            {group.items.map((news) => (
              <NewsRow key={news.id} news={news} />
            ))}
          </ul>
        </section>
      ))}
    </section>
  )
}

function NewsRow({ news }: { news: NewsSummary }) {
  const { day, month, weekday } = readerDateParts(news.publishedAt)
  return (
    <li className="row">
      <time className="row-date" dateTime={news.publishedAt}>
        <span className="row-day">
          {day}.{month}
        </span>
        <span className="row-weekday">{capitalize(weekday)}</span>
      </time>
      <div className="row-copy">
        <TopicTags news={news} />
        <h4>
          <Link to={newsPath(news.slug)}>{news.title}</Link>
        </h4>
        <p className="summary">{news.summary}</p>
      </div>
    </li>
  )
}

/** Weekday and full date: "Thứ Bảy, 22.11.2026". */
function DateLine({ iso }: { iso: string }) {
  const { weekday } = readerDateParts(iso)
  return (
    <p className="date-line">
      <time dateTime={iso}>
        {capitalize(weekday)}, {formatReaderShortDate(iso)}
      </time>
    </p>
  )
}

/**
 * The Topics of an item, as the kicker above its title: a colored square and
 * the name, each a link to its Topic Home. The color stands in for a picture:
 * the eye finds "a Java item" before it reads. It is never the only signal.
 */
function TopicTags({ news }: { news: NewsSummary }) {
  if (news.topics.length === 0) {
    return null
  }
  return (
    <ul aria-label={`Chủ đề của ${news.title}`} className="tags">
      {news.topics.map((topic) => (
        <li key={topic.id}>
          <Link className={`swatch-${topicSwatchOf(topic.slug)}`} to={topicHomePath(topic.slug)}>
            {topic.name}
          </Link>
        </li>
      ))}
    </ul>
  )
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

function capitalize(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1)
}
