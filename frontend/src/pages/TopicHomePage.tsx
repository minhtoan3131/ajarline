import type { ReactNode } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'

import { seriesIndexPath } from '../features/learning-navigation/learningRoutes'
import { newsIndexPath } from '../features/news-reading/newsRoutes'
import type { PublicTopic, TopicContentItem, TopicContentPage } from '../features/topic-browsing/model/publicTopic'
import {
  contextTrailOf,
  groupTopicContent,
  readerPathOf,
  type TopicContentGroup,
  type TopicContentGroupKey,
} from '../features/topic-browsing/model/topicContentGroups'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { useTopicHome } from '../features/topic-browsing/useTopicHome'
import { formatReaderDate, formatReaderShortDate } from '../shared/lib/formatReaderDate'
import { pageFromQuery } from '../shared/lib/pageFromQuery'
import { Pagination } from '../shared/ui/Pagination'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import { NotFoundPage } from './NotFoundPage'
import './TopicHomePage.css'

interface GroupHead {
  title: string
  lead: string
  link?: { label: string; path: string }
}

const GROUP_HEADS: Record<TopicContentGroupKey, GroupHead> = {
  series: {
    title: 'Series thuộc chủ đề này',
    lead: 'Học theo một lộ trình có thứ tự, qua các Module và bài viết nối tiếp nhau.',
    link: { label: 'Xem tất cả Series', path: seriesIndexPath() },
  },
  'in-series': {
    title: 'Module và bài viết trong Series',
    lead: 'Những phần nằm trong một Series. Mỗi mục ghi rõ Series chứa nó.',
  },
  standalone: {
    title: 'Bài viết độc lập thuộc chủ đề này',
    lead: 'Mỗi bài đọc riêng được, không cần theo một Series.',
    link: { label: 'Tìm thêm bài viết', path: '/search' },
  },
  news: {
    title: 'Tin công nghệ thuộc chủ đề này',
    lead: 'Thay đổi công nghệ liên quan, tóm tắt ngắn và dẫn nguồn.',
    link: { label: 'Xem toàn bộ Tin công nghệ', path: newsIndexPath() },
  },
}

/** Id of a group section. The group index links to it. */
function groupId(key: TopicContentGroupKey): string {
  return `topic-group-${key}`
}

function twoDigits(value: number): string {
  return String(value).padStart(2, '0')
}

export function TopicHomePage() {
  const { slug = '' } = useParams()
  const [searchParams] = useSearchParams()
  const page = pageFromQuery(searchParams.get('page'))
  const { state, retry } = useTopicHome(slug, page)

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
          <ReaderStateBlock kind="error" text="Không tải được chủ đề do lỗi kết nối hoặc máy chủ." onRetry={retry} />
        </ReaderPage>
      )
    case 'found':
      return (
        <ReaderPage width="full">
          <TopicHome topic={state.topic} content={state.content} />
        </ReaderPage>
      )
  }
}

/**
 * Topic Home. It shows only the groups that have items on this page. The
 * content list is paged and has no total, so the page shows no counts.
 */
function TopicHome({ topic, content }: { topic: PublicTopic; content: TopicContentPage }) {
  const groups = groupTopicContent(content.items)
  const readingGroup = groups.find((group) => group.key === 'standalone' || group.key === 'in-series')

  return (
    <div className="reader-topic-home">
      <title>{`${topic.name} · Ajarline`}</title>
      <section aria-labelledby="topic-title" className="topic-intro">
        <div className="shell">
          <nav aria-label="Đường dẫn điều hướng" className="breadcrumbs">
            <Link to="/">Trang chủ</Link>
            <span aria-hidden="true">/</span>
            <Link to="/topics">Chủ đề</Link>
            <span aria-hidden="true">/</span>
            <span aria-current="page">{topic.name}</span>
          </nav>
          <div className="intro-grid">
            <div className="intro-main">
              <h1 id="topic-title">{topic.name}</h1>
              {topic.description && <p className="lead">{topic.description}</p>}
            </div>
            {groups.length > 0 && (
              <div className="intro-index">
                <p className="intro-index-label">Trên trang này</p>
                <nav aria-label="Đi tới nhóm nội dung">
                  <ul>
                    {groups.map((group) => (
                      <li key={group.key}>
                        <a href={`#${groupId(group.key)}`}>
                          {group.label}
                          {/* A down arrow: the link moves down this page, it opens nothing. */}
                          <svg aria-hidden="true" fill="none" height="16" viewBox="0 0 24 24" width="16">
                            <path d="M12 5v14m-6-6 6 6 6-6" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="1.8" />
                          </svg>
                        </a>
                      </li>
                    ))}
                  </ul>
                </nav>
              </div>
            )}
          </div>
        </div>
      </section>

      {groups.map((group) => (
        <TopicGroupSection key={group.key} group={group}>
          {group.key === 'series' && (
            <SeriesZone items={group.items} readingGroup={readingGroup} topicSlug={topic.slug} />
          )}
          {(group.key === 'in-series' || group.key === 'standalone') && <ReadingList items={group.items} topicSlug={topic.slug} />}
          {group.key === 'news' && <NewsZone items={group.items} topicSlug={topic.slug} />}
        </TopicGroupSection>
      ))}

      <div className="shell topic-page-end">
        {groups.length === 0 ? (
          <ReaderStateBlock kind="empty" text="Trang này không còn nội dung." compact>
            <Link to={topicHomePath(topic.slug)}>Về trang đầu</Link>
          </ReaderStateBlock>
        ) : (
          <Pagination
            page={content.page}
            hasMore={content.hasMore}
            pathOf={(target) => topicHomePath(topic.slug, target)}
          />
        )}
      </div>

      <section aria-labelledby="topic-outro-title" className="outro">
        <div className="shell outro-inner">
          <div>
            <h2 id="topic-outro-title">Đi tiếp từ Topic này</h2>
            <p>Đổi sang một chủ đề khác, hoặc tìm một vấn đề cụ thể hơn.</p>
          </div>
          <div className="outro-actions">
            <Link to="/topics">Xem các chủ đề khác</Link>
            <Link to="/search">Tìm kiếm trong Ajarline</Link>
          </div>
        </div>
      </section>
    </div>
  )
}

function TopicGroupSection({ group, children }: { group: TopicContentGroup; children: ReactNode }) {
  const head = GROUP_HEADS[group.key]
  const titleId = `${groupId(group.key)}-title`

  return (
    <section aria-labelledby={titleId} className={`section-shell group-${group.key}`} id={groupId(group.key)}>
      <div className="shell">
        <div className="section-head">
          <div>
            <h2 id={titleId}>{head.title}</h2>
            <p>{head.lead}</p>
          </div>
          {head.link && (
            <Link className="section-link" to={head.link.path}>
              {head.link.label}
            </Link>
          )}
        </div>
        {children}
      </div>
    </section>
  )
}

/** Opens the item, or shows only its title when the Reader has no page for its type. */
function ItemTitle({ item, className }: { item: TopicContentItem; className?: string }) {
  const path = readerPathOf(item)
  return path === null ? (
    <span className={className}>{item.title}</span>
  ) : (
    <Link className={className} to={path}>
      {item.title}
    </Link>
  )
}

function SeriesZone({
  items,
  readingGroup,
  topicSlug,
}: {
  items: TopicContentItem[]
  readingGroup?: TopicContentGroup
  topicSlug: string
}) {
  const firstPath = readerPathOf(items[0])

  return (
    <div className="series-zone">
      <div className="series-list">
        {items.map((item) => (
          <article key={item.id} className="series-main">
            <span aria-hidden="true" className="series-mark">
              Series
            </span>
            <h3>
              <ItemTitle item={item} />
            </h3>
            <p className="series-summary">{item.summary}</p>
            <p className="series-meta">Cập nhật {formatReaderDate(item.updatedAt)}</p>
            <div className="series-bottom">
              <OtherTopicChips item={item} topicSlug={topicSlug} />
              <SeriesHomeLink item={item} />
            </div>
          </article>
        ))}
      </div>
      <aside aria-label="Cách bắt đầu với Topic này" className="series-side">
        <div className="side-item">
          <p className="side-title">Mới bắt đầu?</p>
          <p>Đi từ Series để có nền tảng trước khi đọc các bài tách rời.</p>
          {firstPath && <Link to={firstPath}>Đi tới Series</Link>}
        </div>
        {readingGroup && (
          <div className="side-item">
            <p className="side-title">Chỉ cần một câu trả lời?</p>
            <p>Các bài bên dưới đi thẳng vào từng vấn đề cụ thể.</p>
            <a href={`#${groupId(readingGroup.key)}`}>Xem bài đọc</a>
          </div>
        )}
      </aside>
    </div>
  )
}

/**
 * Other Topics of an item, as links. The Topic being viewed would repeat on
 * every item, so it is left out. The reference page has no such links; the
 * Reader keeps them so a reader can move to a related Topic.
 */
function OtherTopicChips({
  item,
  topicSlug,
  className,
}: {
  item: TopicContentItem
  topicSlug: string
  className?: string
}) {
  const others = item.topics.filter((other) => other.slug !== topicSlug)
  if (others.length === 0) {
    return null
  }
  return (
    <ul className={['topic-links', className].filter(Boolean).join(' ')} aria-label={`Chủ đề khác của ${item.title}`}>
      {others.map((other) => (
        <li key={other.id}>
          <Link className="inline-chip" to={topicHomePath(other.slug)}>
            {other.name}
          </Link>
        </li>
      ))}
    </ul>
  )
}

function SeriesHomeLink({ item }: { item: TopicContentItem }) {
  const path = readerPathOf(item)
  return path === null ? null : (
    <Link className="series-open" to={path} aria-label={`Mở Series: ${item.title}`}>
      Mở Series
      <svg aria-hidden="true" fill="none" height="18" viewBox="0 0 24 24" width="18">
        <path d="M5 12h14m-6-6 6 6-6 6" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="1.8" />
      </svg>
    </Link>
  )
}

/** Where a reading item sits, or null for a standalone article (its group already says so). */
function readingContextOf(item: TopicContentItem): string | null {
  if (item.type === 'module') {
    return item.context.series === null ? 'Module' : `Module trong Series ${item.context.series.title}`
  }
  const trail = contextTrailOf(item)
  return trail === null ? null : `Trong Series ${trail}`
}

function ReadingList({ items, topicSlug }: { items: TopicContentItem[]; topicSlug: string }) {
  return (
    <ol className="reading-list">
      {items.map((item, index) => {
        const context = readingContextOf(item)
        return (
          <li key={item.id} className="reading-item">
            <span aria-hidden="true" className="reading-index">
              {twoDigits(index + 1)}
            </span>
            <div className="reading-body">
              {context && <p className="reading-context">{context}</p>}
              <h3>
                <ItemTitle item={item} className="reading-title" />
              </h3>
              <p className="reading-desc">{item.summary}</p>
              <OtherTopicChips item={item} topicSlug={topicSlug} className="item-topics" />
            </div>
          </li>
        )
      })}
    </ol>
  )
}

function NewsZone({ items, topicSlug }: { items: TopicContentItem[]; topicSlug: string }) {
  return (
    <div className="news-zone">
      {items.map((item) => (
        <article key={item.id} className="news-item">
          <div className="news-topline">
            <span>{item.topics.map((topic) => topic.name).join(' / ')}</span>
            <time dateTime={item.publishedAt}>{formatReaderShortDate(item.publishedAt)}</time>
          </div>
          <h3>
            <ItemTitle item={item} />
          </h3>
          <p>{item.summary}</p>
          <OtherTopicChips item={item} topicSlug={topicSlug} className="item-topics" />
        </article>
      ))}
    </div>
  )
}
