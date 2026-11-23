import { Link, useParams } from 'react-router'

import { ExternalLink } from '../features/content-rendering/ExternalLink'
import { MarkdownRenderer } from '../features/content-rendering/MarkdownRenderer'
import { safeLinkHref } from '../features/content-rendering/urlPolicy'
import { NEWS_TYPE_LABEL } from '../features/news-reading/components/NewsTypeLabel'
import { NewsSourceBlock } from '../features/news-reading/components/NewsSourceBlock'
import type { NewsSource, PublicNews } from '../features/news-reading/model/publicNews'
import { newsIndexPath } from '../features/news-reading/newsRoutes'
import { usePublicNews } from '../features/news-reading/usePublicNews'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { EDITORIAL_PROFILE } from '../shared/content/editorialProfile'
import { formatReaderDate, readerDateParts } from '../shared/lib/formatReaderDate'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import { NotFoundPage } from './NotFoundPage'
import './NewsPage.css'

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
 * News page: the story in the main column, the date card and the source in
 * the side column. The header says who is responsible for the content on
 * Ajarline and only names the source; the source links are in the source
 * strip after the body and in the side column. A News item has no series,
 * module or previous/next area. Class names follow the reference page; the
 * styles are in NewsPage.css.
 */
function NewsHome({ news }: { news: PublicNews }) {
  return (
    <div className="reader-news-page">
      <title>{`${news.title} · Ajarline`}</title>
      <div className="news-page">
        <div className="shell news-grid">
          <article aria-labelledby="news-title" className="main-col">
            <NewsHeader news={news} />
            <div className="news-copy">
              <MarkdownRenderer markdown={news.bodyMarkdown} linkBehavior="navigate" />
            </div>
            <NewsSourceBlock source={news.source} />
            <NewsContext news={news} />
          </article>
          <aside aria-label="Thông tin của tin" className="side-col">
            <DateCard iso={news.publishedAt} />
            <SourceCheck source={news.source} />
          </aside>
        </div>
      </div>
    </div>
  )
}

function NewsHeader({ news }: { news: PublicNews }) {
  const published = formatReaderDate(news.publishedAt)
  const updated = formatReaderDate(news.updatedAt)

  return (
    <header>
      <div className="eyebrow">
        <span className="live-pill">
          <span aria-hidden="true" className="live-dot" />
          {NEWS_TYPE_LABEL}
        </span>
        {news.topics.length > 0 && (
          <>
            <span aria-hidden="true" className="sep">
              /
            </span>
            <span>{news.topics.map((topic) => topic.name).join(' · ')}</span>
          </>
        )}
      </div>
      <h1 className="news-title" id="news-title">
        {news.title}
      </h1>
      <p className="news-lead">{news.summary}</p>
      <div className="meta">
        <span>
          Xuất bản{' '}
          <strong>
            <time dateTime={news.publishedAt}>{published}</time>
          </strong>
        </span>
        {updated !== published && (
          <span>
            Cập nhật{' '}
            <strong>
              <time dateTime={news.updatedAt}>{updated}</time>
            </strong>
          </span>
        )}
        <span>
          Nguồn: <strong>{news.source.name}</strong>
        </span>
        <span>
          {EDITORIAL_PROFILE.responsibilityLabel}: <strong>{EDITORIAL_PROFILE.displayName}</strong>
        </span>
      </div>
      {news.topics.length > 0 && (
        <ul aria-label="Chủ đề của tin" className="tags">
          {news.topics.map((topic) => (
            <li key={topic.id}>
              <Link className="tag" to={topicHomePath(topic.slug)}>
                {topic.name}
              </Link>
            </li>
          ))}
        </ul>
      )}
    </header>
  )
}

/** Related Topics, when the item has some, and the way back to News Home. */
function NewsContext({ news }: { news: PublicNews }) {
  return (
    <div className="context">
      {news.topics.length > 0 && (
        <section aria-labelledby="news-related-title" className="context-head">
          <h2 className="context-label" id="news-related-title">
            Chủ đề liên quan
          </h2>
          <ul className="context-tags">
            {news.topics.map((topic) => (
              <li key={topic.id}>
                <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
              </li>
            ))}
          </ul>
        </section>
      )}
      <nav aria-label="Về danh sách tin" className="next-grid">
        <Link className="next-card" to={newsIndexPath()}>
          <span>Quay lại</span>
          <b>
            <span aria-hidden="true">← </span>Xem các tin công nghệ khác
          </b>
        </Link>
      </nav>
    </div>
  )
}

/** Publish day of the item on Ajarline, in Vietnam time. */
function DateCard({ iso }: { iso: string }) {
  const date = readerDateParts(iso)

  return (
    <div className="date-card">
      <span>
        {date.month} / {date.year}
      </span>
      <strong>
        <time dateTime={iso}>{date.day}</time>
      </strong>
      <small>{date.weekday}</small>
    </div>
  )
}

/** The source again at the side, linked only when its URL passes the URL policy. */
function SourceCheck({ source }: { source: NewsSource }) {
  const href = safeLinkHref(source.url)

  return (
    <div className="signal-source">
      <span>Nguồn kiểm chứng</span>
      {href === null ? <b>{source.name}</b> : <ExternalLink href={href}>{source.name}</ExternalLink>}
    </div>
  )
}
