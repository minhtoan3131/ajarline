import { Link, useParams } from 'react-router'

import { MarkdownRenderer } from '../features/content-rendering/MarkdownRenderer'
import { NewsSourceBlock } from '../features/news-reading/components/NewsSourceBlock'
import { NewsTopicTags } from '../features/news-reading/components/NewsTopicTags'
import type { NewsSummary } from '../features/news-reading/model/newsCollection'
import type { PublicNews } from '../features/news-reading/model/publicNews'
import { newsIndexPath, newsPath } from '../features/news-reading/newsRoutes'
import { useNewsIndex } from '../features/news-reading/useNewsIndex'
import { usePublicNews } from '../features/news-reading/usePublicNews'
import { EDITORIAL_PROFILE } from '../shared/content/editorialProfile'
import { formatReaderDate, formatReaderShortDate, readerDateParts } from '../shared/lib/formatReaderDate'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import { NotFoundPage } from './NotFoundPage'
import './NewsPage.css'

/** Other News at the end of the page. One extra is asked for, in case the current item is among them. */
const OTHER_NEWS = 3

export function NewsPage() {
  const { slug = '' } = useParams()
  const { state, retry } = usePublicNews(slug)

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="article">
          <ReaderStateBlock kind="loading" text="Đang tải tin…" />
        </ReaderPage>
      )
    case 'not-found':
      return <NotFoundPage />
    case 'failed':
      return (
        <ReaderPage width="article">
          <ReaderStateBlock kind="error" text="Không tải được tin do lỗi kết nối hoặc máy chủ." onRetry={retry} />
        </ReaderPage>
      )
    case 'found':
      return (
        <ReaderPage width="full">
          <NewsHome news={state.news} />
        </ReaderPage>
      )
  }
}

/**
 * The News page, in the same grammar as News Home: the day in a narrow
 * column, the story in a reading column beside it. After the body comes the
 * source, the main way to check the item, then the newest other News, so the
 * page never ends in a dead end. A News item has no series, module or
 * previous/next item. The styles are in NewsPage.css.
 */
function NewsHome({ news }: { news: PublicNews }) {
  return (
    <div className="reader-news-page">
      <title>{`${news.title} · Ajarline`}</title>
      <article aria-labelledby="news-title">
        <NewsHeader news={news} />
        <div className="news-body">
          <div className="shell news-grid">
            <div className="news-main">
              <div className="news-copy">
                <MarkdownRenderer markdown={news.bodyMarkdown} linkBehavior="navigate" />
              </div>
              <NewsSourceBlock source={news.source} />
            </div>
          </div>
        </div>
      </article>
      <OtherNews currentId={news.id} />
    </div>
  )
}

function NewsHeader({ news }: { news: PublicNews }) {
  const updated = formatReaderDate(news.updatedAt)

  return (
    <header className="news-head">
      <div className="shell news-grid">
        <div className="news-aside">
          <nav aria-label="Về danh sách tin">
            <Link className="back-link" to={newsIndexPath()}>
              <span aria-hidden="true">←</span>
              <span>Tin công nghệ</span>
            </Link>
          </nav>
          <DayMark iso={news.publishedAt} />
        </div>
        <div className="news-main">
          <NewsTopicTags topics={news.topics} label="Chủ đề của tin" />
          <h1 id="news-title">{news.title}</h1>
          <p className="news-lead">{news.summary}</p>
          <p className="byline">
            <span>
              Theo <strong>{news.source.name}</strong>
            </span>
            <span>
              {EDITORIAL_PROFILE.responsibilityLabel}: <strong>{EDITORIAL_PROFILE.displayName}</strong>
            </span>
            {updated !== formatReaderDate(news.publishedAt) && (
              <span>
                Cập nhật <time dateTime={news.updatedAt}>{updated}</time>
              </span>
            )}
          </p>
        </div>
      </div>
    </header>
  )
}

/** The day Ajarline published the item, in Vietnam time: the large mark of a News page. */
function DayMark({ iso }: { iso: string }) {
  const { day, month, year, weekday } = readerDateParts(iso)

  return (
    <p className="day-mark">
      <span className="day-label">Đăng ngày</span>
      <time dateTime={iso}>
        <span className="day-number">{day}</span>
        <span className="day-rest">
          tháng {Number(month)}, {year}
          <br />
          {weekday.charAt(0).toUpperCase() + weekday.slice(1)}
        </span>
      </time>
    </p>
  )
}

/**
 * The newest other News, in the columns of News Home. While they load, or
 * when they fail, only the link to News Home shows: they are a way onward,
 * not part of the item.
 */
function OtherNews({ currentId }: { currentId: string }) {
  const { state } = useNewsIndex(0, OTHER_NEWS + 1)
  const others: NewsSummary[] =
    state.status === 'found'
      ? state.collection.items.filter((item) => item.id !== currentId).slice(0, OTHER_NEWS)
      : []

  return (
    <section aria-labelledby="other-news-title" className="other-news">
      <div className="shell">
        <h2 id="other-news-title" className="section-title">
          Tin mới khác
        </h2>
        {others.length > 0 && (
          <ul aria-label="Các tin mới khác" className="other-list">
            {others.map((item) => (
              <li key={item.id} className="other">
                <NewsTopicTags topics={item.topics} label={`Chủ đề của ${item.title}`} />
                <h3>
                  <Link to={newsPath(item.slug)}>{item.title}</Link>
                </h3>
                <p className="other-date">
                  <time dateTime={item.publishedAt}>{formatReaderShortDate(item.publishedAt)}</time>
                </p>
              </li>
            ))}
          </ul>
        )}
        <Link className="all-news" to={newsIndexPath()}>
          Xem tất cả tin công nghệ
        </Link>
      </div>
    </section>
  )
}
