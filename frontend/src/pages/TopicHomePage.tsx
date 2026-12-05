import type { ReactNode } from 'react'
import { Link, useParams } from 'react-router'

import { SeriesCard } from '../features/learning-navigation/components/SeriesCard'
import { seriesIndexPath } from '../features/learning-navigation/learningRoutes'
import { newsIndexPath } from '../features/news-reading/newsRoutes'
import { standaloneIndexPath } from '../features/article-browsing/articleRoutes'
import { TopicChips } from '../features/topic-browsing/components/TopicChips'
import type { PublicTopic, TopicContentItem } from '../features/topic-browsing/model/publicTopic'
import { groupByRoute, groupTopicContent, readerPathOf } from '../features/topic-browsing/model/topicContentGroups'
import { useTopicHome } from '../features/topic-browsing/useTopicHome'
import { useTopicZone, type TopicZone } from '../features/topic-browsing/useTopicZone'
import { illustrations } from '../shared/assets/illustrations'
import { formatReaderShortDate, readerDateParts } from '../shared/lib/formatReaderDate'
import { Breadcrumbs } from '../shared/ui/Breadcrumbs'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import { TopicPicture } from '../shared/ui/TopicPicture'
import { NotFoundPage } from './NotFoundPage'
import './TopicHomePage.css'

type ZoneKey = 'series' | 'in-series' | 'standalone' | 'news'

/** The way in to each zone, worded by how the content is read. */
const WAYS: Record<ZoneKey, { picture: string; title: string; text: string }> = {
  series: { picture: illustrations.pathNight, title: 'Học theo lộ trình', text: 'Series có thứ tự, từ nền tảng' },
  'in-series': { picture: illustrations.spotModule, title: 'Một phần trong lộ trình', text: 'Module và bài thuộc Series' },
  standalone: { picture: illustrations.spotArticle, title: 'Đọc một bài', text: 'Bài độc lập, gọn một vấn đề' },
  news: { picture: illustrations.spotNews, title: 'Cập nhật', text: 'Tin công nghệ có nguồn' },
}

/** Id of a zone section. The list of ways links to it. */
function zoneId(key: ZoneKey): string {
  return `topic-zone-${key}`
}

export function TopicHomePage() {
  const { slug = '' } = useParams()
  // Each Topic starts again: no content of the Topic before may stay.
  return <TopicHomeScreen key={slug} slug={slug} />
}

function TopicHomeScreen({ slug }: { slug: string }) {
  const { state, retry } = useTopicHome(slug)
  // The zones are asked for beside the Topic, so they do not wait for it.
  const series = useTopicZone(slug, 'series')
  const reading = useTopicZone(slug, 'module,article')
  const news = useTopicZone(slug, 'news')

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="hub">
          <ReaderStateBlock kind="loading" text="Đang tải chủ đề…" />
        </ReaderPage>
      )
    case 'not-found':
      return <NotFoundPage />
    case 'failed':
      return (
        <ReaderPage width="hub">
          <ReaderStateBlock
            kind="error"
            text="Không tải được chủ đề do lỗi kết nối hoặc máy chủ."
            onRetry={() => {
              retry()
              for (const zone of [series, reading, news]) {
                if (zone.status === 'failed') {
                  zone.retry()
                }
              }
            }}
          />
        </ReaderPage>
      )
    case 'found':
      return (
        <ReaderPage width="full">
          <TopicHome topic={state.topic} series={series} reading={reading} news={news} />
        </ReaderPage>
      )
  }
}

/**
 * Topic Home: the shelf of one Topic, then what to learn on the left and what
 * is new on the right. Each zone loads, fails and grows on its own, and a zone
 * with nothing in it does not show. The content has no total, so no counts.
 */
function TopicHome({
  topic,
  series,
  reading,
  news,
}: {
  topic: PublicTopic
  series: TopicZone
  reading: TopicZone
  news: TopicZone
}) {
  const readingGroups = groupTopicContent(reading.items)
  const inSeries = readingGroups.find((group) => group.key === 'in-series')?.items ?? []
  const standalone = readingGroups.find((group) => group.key === 'standalone')?.items ?? []
  const present: ZoneKey[] = [
    ...(series.items.length > 0 ? ['series' as const] : []),
    ...(inSeries.length > 0 ? ['in-series' as const] : []),
    ...(standalone.length > 0 ? ['standalone' as const] : []),
    ...(news.items.length > 0 ? ['news' as const] : []),
  ]

  const showSeries = isShown(series)
  const showReading = isShown(reading)
  const showNews = isShown(news)
  const hasLearning = showSeries || showReading
  // "More" belongs to the last of the two groups that share one request.
  const moreOfReading = <MoreOfZone zone={reading} label="Xem thêm Module và bài viết" />

  return (
    <div className="reader-learning reader-topic-home">
      <title>{`${topic.name} · Ajarline`}</title>
      <TopicHead topic={topic} ways={present} />

      <div className="topic-body">
        <div className={hasLearning && showNews ? 'shell topic-columns' : 'shell topic-columns is-single'}>
          {!hasLearning && !showNews && (
            <ReaderStateBlock kind="empty" text="Chủ đề này chưa có nội dung công khai." compact />
          )}
          {hasLearning && (
            <div className="topic-learn">
              {showSeries && (
                <Zone
                  id="series"
                  title="Series"
                  lead="Học theo một lộ trình có thứ tự, qua các Module và bài nối tiếp nhau."
                  link={{ label: 'Tất cả Series', path: seriesIndexPath() }}
                >
                  <ZoneBody zone={series} failedText="Không tải được Series của chủ đề này.">
                    <ul aria-label="Series của chủ đề" className="series-grid">
                      {series.items.map((item) => (
                        <SeriesCard
                          key={item.id}
                          coverTopic={item.topics[0]}
                          series={{ ...item, topics: otherTopicsOf(item, topic.slug) }}
                        />
                      ))}
                    </ul>
                    <MoreOfZone zone={series} label="Xem thêm Series" />
                  </ZoneBody>
                </Zone>
              )}
              {showReading && reading.items.length === 0 && (
                <Zone id="in-series" title="Module và bài viết">
                  <ZoneBody zone={reading} failedText="Không tải được Module và bài viết của chủ đề này." />
                </Zone>
              )}
              {inSeries.length > 0 && (
                <Zone
                  id="in-series"
                  title="Trong Series"
                  lead="Module và bài viết nằm trong một lộ trình. Đọc riêng được; muốn đủ mạch thì mở cả Series."
                >
                  <RouteList items={inSeries} topicSlug={topic.slug} />
                  {standalone.length === 0 && moreOfReading}
                </Zone>
              )}
              {standalone.length > 0 && (
                <Zone
                  id="standalone"
                  title="Bài viết độc lập"
                  lead="Mỗi bài trả lời gọn một vấn đề, không cần theo Series."
                  link={{ label: 'Tất cả bài viết độc lập', path: standaloneIndexPath() }}
                >
                  <ArticleList items={standalone} topicSlug={topic.slug} />
                  {moreOfReading}
                </Zone>
              )}
            </div>
          )}
          {showNews && (
            <aside aria-label="Tin công nghệ của chủ đề" className="topic-news">
              <div aria-hidden="true" className="topic-news-window">
                <img alt="" decoding="async" height="230" loading="lazy" src={illustrations.windowDawn} width="560" />
              </div>
              <Zone id="news" title="Tin công nghệ" lead="Thay đổi liên quan, tóm tắt ngắn. Mới nhất ở trên.">
                <ZoneBody zone={news} failedText="Không tải được tin của chủ đề này.">
                  <NewsList items={news.items} topicSlug={topic.slug} />
                  <MoreOfZone zone={news} label="Xem thêm tin" />
                </ZoneBody>
                <Link className="reader-text-link" to={newsIndexPath()}>
                  Tất cả Tin công nghệ
                </Link>
              </Zone>
            </aside>
          )}
        </div>
      </div>

      <section aria-labelledby="topic-outro-title" className="topic-outro">
        <div className="shell">
          <div className="topic-outro-head">
            <h2 id="topic-outro-title">Đi tiếp từ chủ đề này</h2>
            <Link className="reader-more" to="/topics">
              Tất cả chủ đề
            </Link>
          </div>
          <div className="topic-search-line">
            <p>Cần một vấn đề cụ thể hơn, có thể nằm ở nhiều chủ đề?</p>
            <Link className="reader-more" to="/search">
              Tìm theo từ khóa
            </Link>
          </div>
        </div>
      </section>
    </div>
  )
}

/** A zone shows while it is on its way, when it failed, and when it has items. */
function isShown(zone: TopicZone): boolean {
  return zone.status !== 'ready' || zone.items.length > 0
}

function TopicHead({ topic, ways }: { topic: PublicTopic; ways: ZoneKey[] }) {
  return (
    <section aria-labelledby="topic-title" className="topic-head">
      <div className="shell">
        <Breadcrumbs
          items={[{ label: 'Trang chủ', to: '/' }, { label: 'Chủ đề', to: '/topics' }, { label: topic.name }]}
        />
        <div className="topic-head-grid">
          <div>
            <p className="kicker">Chủ đề</p>
            <h1 id="topic-title">{topic.name}</h1>
            {topic.description && <p className="lead">{topic.description}</p>}
            {ways.length > 0 && (
              <nav aria-labelledby="topic-ways-title" className="topic-ways">
                <h2 id="topic-ways-title">Đọc theo cách nào</h2>
                <ul>
                  {ways.map((key) => (
                    <li key={key}>
                      <a href={`#${zoneId(key)}`}>
                        <img alt="" decoding="async" height="44" src={WAYS[key].picture} width="44" />
                        <span>
                          <b>{WAYS[key].title}</b>
                          <small>{WAYS[key].text}</small>
                        </span>
                      </a>
                    </li>
                  ))}
                </ul>
              </nav>
            )}
          </div>
          <figure aria-hidden="true" className="topic-head-picture">
            <TopicPicture eager height={240} sizes="(max-width: 40rem) 90vw, 480px" topic={topic} width={240} />
          </figure>
        </div>
      </div>
    </section>
  )
}

function Zone({
  id,
  title,
  lead,
  link,
  children,
}: {
  id: ZoneKey
  title: string
  lead?: string
  link?: { label: string; path: string }
  children: ReactNode
}) {
  const titleId = `${zoneId(id)}-title`
  return (
    <section aria-labelledby={titleId} className={`topic-zone zone-${id}`} id={zoneId(id)}>
      <div className="topic-zone-head">
        <h2 id={titleId}>{title}</h2>
        {link && (
          <Link className="reader-text-link" to={link.path}>
            {link.label}
          </Link>
        )}
        {lead && <p>{lead}</p>}
      </div>
      {children}
    </section>
  )
}

/** The items of a zone, or what stands for them while the first page is not there. */
function ZoneBody({ zone, failedText, children }: { zone: TopicZone; failedText: string; children?: ReactNode }) {
  if (zone.items.length > 0) {
    return children
  }
  if (zone.status === 'failed') {
    return <ReaderStateBlock kind="error" text={failedText} onRetry={zone.retry} compact />
  }
  return (
    <div className="topic-zone-wait" role="status">
      <span className="visually-hidden">Đang tải nội dung…</span>
      <span aria-hidden="true" />
      <span aria-hidden="true" />
    </div>
  )
}

/** Asks for the next page of a zone. A failure keeps the items and offers to try again. */
function MoreOfZone({ zone, label }: { zone: TopicZone; label: string }) {
  if (zone.status === 'failed') {
    return <ReaderStateBlock kind="error" text="Không tải được phần tiếp theo." onRetry={zone.retry} compact />
  }
  if (!zone.hasMore) {
    return null
  }
  const loading = zone.status === 'loading'
  return (
    <p className="topic-more">
      <button
        aria-disabled={loading}
        className="button-line"
        type="button"
        onClick={() => {
          if (!loading) {
            zone.loadMore()
          }
        }}
      >
        {loading ? 'Đang tải…' : label}
      </button>
    </p>
  )
}

/** The Topic being viewed would repeat on every item, so it is left out. */
function otherTopicsOf(item: TopicContentItem, topicSlug: string) {
  return item.topics.filter((other) => other.slug !== topicSlug)
}

function OtherTopics({ item, topicSlug }: { item: TopicContentItem; topicSlug: string }) {
  return <TopicChips label={`Chủ đề khác của ${item.title}`} topics={otherTopicsOf(item, topicSlug)} />
}

/** Opens the item, or shows only its title when the Reader has no page for its type. */
function ItemTitle({ item }: { item: TopicContentItem }) {
  const path = readerPathOf(item)
  return path === null ? <span>{item.title}</span> : <Link to={path}>{item.title}</Link>
}

/** Modules and Articles as stations on the path that holds them. */
function RouteList({ items, topicSlug }: { items: TopicContentItem[]; topicSlug: string }) {
  return (
    <ul className="topic-routes">
      {groupByRoute(items).map((route) => (
        <li key={route.key}>
          <p className="topic-route-name">
            <span>{route.kind === 'series' ? 'Trong Series' : 'Trong Module'}</span>
            <Link to={route.path}>{route.title}</Link>
          </p>
          <ol className="topic-stops">
            {route.items.map((item) => (
              <li className={`topic-stop is-${item.type}`} key={item.id}>
                <p className="topic-kind">
                  {item.type === 'module' ? 'Module' : 'Bài viết'}
                  {item.type === 'article' && route.kind === 'series' && item.context.module && (
                    <span>Module {item.context.module.title}</span>
                  )}
                </p>
                <h3>
                  <ItemTitle item={item} />
                </h3>
                <p className="topic-summary">{item.summary}</p>
                <OtherTopics item={item} topicSlug={topicSlug} />
              </li>
            ))}
          </ol>
        </li>
      ))}
    </ul>
  )
}

function ArticleList({ items, topicSlug }: { items: TopicContentItem[]; topicSlug: string }) {
  return (
    <ul className="topic-reads">
      {items.map((item) => (
        <li key={item.id}>
          <p className="topic-date">
            <time dateTime={item.publishedAt}>{formatReaderShortDate(item.publishedAt)}</time>
          </p>
          <h3>
            <ItemTitle item={item} />
          </h3>
          <p className="topic-summary">{item.summary}</p>
          <OtherTopics item={item} topicSlug={topicSlug} />
        </li>
      ))}
    </ul>
  )
}

function NewsList({ items, topicSlug }: { items: TopicContentItem[]; topicSlug: string }) {
  return (
    <ol className="topic-news-list">
      {items.map((item) => {
        const { day, month } = readerDateParts(item.publishedAt)
        return (
          <li key={item.id}>
            <time className="topic-news-date" dateTime={item.publishedAt}>
              <b>{day}</b>
              <span>th{month}</span>
            </time>
            <div>
              <h3>
                <ItemTitle item={item} />
              </h3>
              <p className="topic-summary">{item.summary}</p>
              <OtherTopics item={item} topicSlug={topicSlug} />
            </div>
          </li>
        )
      })}
    </ol>
  )
}
