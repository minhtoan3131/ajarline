import '@fontsource/be-vietnam-pro/700.css'
import '@fontsource/be-vietnam-pro/800.css'

import { useRef, type ReactNode } from 'react'
import { Link, useParams } from 'react-router'

import { ExternalLink } from '../features/content-rendering/ExternalLink'
import { MarkdownRenderer } from '../features/content-rendering/MarkdownRenderer'
import { safeLinkHref } from '../features/content-rendering/urlPolicy'
import { NewsPicture } from '../features/news-reading/components/NewsPicture'
import { NewsSourceBlock } from '../features/news-reading/components/NewsSourceBlock'
import { NewsStateNote } from '../features/news-reading/components/NewsStateNote'
import { NewsTopics } from '../features/news-reading/components/NewsTopics'
import { ReadingProgress } from '../features/news-reading/components/ReadingProgress'
import type { NewsSummary } from '../features/news-reading/model/newsCollection'
import type { PublicNews } from '../features/news-reading/model/publicNews'
import { newsIndexPath, newsPath } from '../features/news-reading/newsRoutes'
import { useNewsIndex } from '../features/news-reading/useNewsIndex'
import { usePublicNews } from '../features/news-reading/usePublicNews'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { EDITORIAL_PROFILE } from '../shared/content/editorialProfile'
import { formatReaderWeekdayDate } from '../shared/lib/formatReaderDate'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { NotFoundPage } from './NotFoundPage'
import '../features/news-reading/components/news.css'
import './NewsPage.css'

/** Other News at the end of the page. One extra is asked for, in case the current item is among them. */
const OTHER_NEWS = 3

export function NewsPage() {
  const { slug = '' } = useParams()
  const { state, retry } = usePublicNews(slug)

  switch (state.status) {
    case 'loading':
      return (
        <NewsFrame>
          <NewsSkeleton />
        </NewsFrame>
      )
    case 'not-found':
      return <NotFoundPage />
    case 'failed':
      return (
        <NewsFrame>
          <div className="shell news-state">
            <BackToNews />
            <NewsStateNote
              failed
              level={1}
              title="Không tải được tin"
              text="Có lỗi kết nối hoặc máy chủ. Thử tải lại; các tin khác vẫn xem được ở trang Tin công nghệ."
            >
              <button type="button" className="news-text-action" onClick={retry}>
                Thử lại
              </button>
            </NewsStateNote>
          </div>
        </NewsFrame>
      )
    case 'found':
      return (
        <NewsFrame>
          <NewsArticle news={state.news} />
        </NewsFrame>
      )
  }
}

function NewsFrame({ children }: { children: ReactNode }) {
  return (
    <ReaderPage width="full">
      <div className="reader-news reader-news-page">{children}</div>
    </ReaderPage>
  )
}

function NewsSkeleton() {
  return (
    <>
      <p className="visually-hidden" role="status">
        Đang tải tin…
      </p>
      <div aria-hidden="true" className="shell news-loading">
        <div className="skeleton skeleton-label" />
        <div className="skeleton skeleton-title" />
        <div className="skeleton skeleton-title skeleton-short" />
        <div className="skeleton skeleton-line" />
        <div className="skeleton skeleton-picture" />
      </div>
    </>
  )
}

/**
 * The News page, set like a newspaper story: Topics, headline, summary and who
 * stands behind it, then a wide picture, the body, and beside it the source,
 * the main way to check the item. After it come the newest other News, so the
 * page never ends in a dead end. A News item has no series, module or
 * previous/next item. The styles are in NewsPage.css.
 */
function NewsArticle({ news }: { news: PublicNews }) {
  const body = useRef<HTMLDivElement>(null)

  return (
    <>
      <title>{`${news.title} · Ajarline`}</title>
      <ReadingProgress target={body} />
      <article aria-labelledby="news-title">
        <NewsHeader news={news} />
        <div className="shell">
          <div className="cover">
            <NewsPicture cover={news.cover} eager topics={news.topics} />
          </div>
        </div>
        <div className="shell body-grid">
          <div className="news-copy" ref={body}>
            <MarkdownRenderer markdown={news.bodyMarkdown} linkBehavior="navigate" media={news.media} />
          </div>
          <NewsSourceBlock source={news.source}>
            <NewsFacts news={news} />
          </NewsSourceBlock>
        </div>
      </article>
      <OtherNews currentId={news.id} />
    </>
  )
}

function BackToNews() {
  return (
    <nav aria-label="Về danh sách tin">
      <Link className="back-link" to={newsIndexPath()}>
        <span aria-hidden="true">←</span>
        <span>Tin công nghệ</span>
      </Link>
    </nav>
  )
}

function NewsHeader({ news }: { news: PublicNews }) {
  const sourceHref = safeLinkHref(news.source.url)
  const updated = formatReaderWeekdayDate(news.updatedAt)

  return (
    <header className="news-head">
      <div className="shell">
        <BackToNews />
        <div className="head-inner">
          <NewsTopics topics={news.topics} label="Chủ đề của tin" />
          <h1 id="news-title">{news.title}</h1>
          <p className="news-lead">{news.summary}</p>
          <p className="byline">
            <span>
              Đăng <time dateTime={news.publishedAt}>{formatReaderWeekdayDate(news.publishedAt)}</time>
            </span>
            {updated !== formatReaderWeekdayDate(news.publishedAt) && (
              <span>
                Cập nhật <time dateTime={news.updatedAt}>{updated}</time>
              </span>
            )}
            <span className="byline-source">
              Theo{' '}
              {sourceHref === null ? news.source.name : <ExternalLink href={sourceHref}>{news.source.name}</ExternalLink>}
            </span>
            <span className="byline-editor">
              {EDITORIAL_PROFILE.responsibilityLabel}: <strong>{EDITORIAL_PROFILE.displayName}</strong>
            </span>
          </p>
        </div>
      </div>
    </header>
  )
}

/** What Ajarline knows about its own item, under the source and apart from it. */
function NewsFacts({ news }: { news: PublicNews }) {
  return (
    <dl className="facts">
      <dt>Ajarline đăng</dt>
      <dd>
        <time dateTime={news.publishedAt}>{formatReaderWeekdayDate(news.publishedAt)}</time>
      </dd>
      {news.topics.length > 0 && (
        <>
          <dt>Chủ đề</dt>
          <dd>
            {news.topics.map((topic, index) => (
              <span key={topic.id}>
                {index > 0 && ', '}
                <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
              </span>
            ))}
          </dd>
        </>
      )}
    </dl>
  )
}

/**
 * The newest other News. While they load, or when they fail, only the link to
 * News Home shows: they are a way onward, not part of the item.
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
        <div className="section-head">
          <h2 id="other-news-title">Tin mới khác</h2>
          <Link className="all-news" to={newsIndexPath()}>
            Xem tất cả tin công nghệ
          </Link>
        </div>
        {others.length > 0 && (
          <ul aria-label="Các tin mới khác" className="tiles">
            {others.map((item) => (
              <li key={item.id} className="story">
                <NewsPicture cover={item.cover} topics={item.topics} />
                <div>
                  <NewsTopics topics={item.topics} label={`Chủ đề của ${item.title}`} />
                  <h3>
                    <Link to={newsPath(item.slug)}>{item.title}</Link>
                  </h3>
                  <p className="meta">
                    <time dateTime={item.publishedAt}>{formatReaderWeekdayDate(item.publishedAt)}</time>
                  </p>
                </div>
              </li>
            ))}
          </ul>
        )}
      </div>
    </section>
  )
}
