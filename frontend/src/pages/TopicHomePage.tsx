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

const ASIDE_LABEL = 'Trong Topic này'
const ASIDE_TEXT =
  'Trang này gom những lối vào đáng chú ý cho một chủ đề: Series để học có cấu trúc, bài đọc độc lập để đi thẳng vào vấn đề và Tin công nghệ để theo dõi thay đổi liên quan.'
const ANCHOR_COPY = 'Một bản đồ nội dung theo Topic — không phải taxonomy cứng, mà là điểm nối biên tập.'
const OUTRO_TEXT =
  'Topic là một lối vào mở: bạn có thể quay về danh mục Chủ đề để chuyển sang một hướng học khác, hoặc dùng Tìm kiếm để kết hợp Topic với một vấn đề cụ thể hơn.'
const OUTRO_NOTE =
  'Một nội dung có thể đồng thời xuất hiện trong Series, như bài đọc độc lập, hoặc trong Tin công nghệ. Topic kết nối chúng theo ý nghĩa nội dung, không áp đặt chúng vào một cấu trúc thứ bậc duy nhất.'

interface GroupHead {
  kicker: string
  title: string
  lead: (topicName: string) => string
  link?: { label: string; path: string }
}

const GROUP_HEADS: Record<TopicContentGroupKey, GroupHead> = {
  series: {
    kicker: 'Học có cấu trúc',
    title: 'Series thuộc chủ đề này',
    lead: () =>
      'Nếu bạn muốn theo một lộ trình có thứ tự, Series là lối vào chính. Chúng tổ chức Module và Article để đi qua chủ đề theo một nhịp học rõ ràng.',
    link: { label: 'Xem tất cả Series ↗', path: seriesIndexPath() },
  },
  'in-series': {
    kicker: 'Đọc trong lộ trình',
    title: 'Module và bài viết trong Series',
    lead: (name) =>
      `Những Module và bài viết nằm trong một Series, được gắn Topic ${name}. Mỗi mục ghi rõ Series chứa nó để bạn biết nó đứng ở đâu trong lộ trình.`,
  },
  standalone: {
    kicker: 'Đi thẳng vào vấn đề',
    title: 'Bài viết độc lập thuộc chủ đề này',
    lead: (name) =>
      `Những bài viết độc lập được gắn Topic ${name}. Mỗi bài đọc riêng được, không cần đi theo một Series.`,
    link: { label: 'Tìm thêm bài viết ↗', path: '/search' },
  },
  news: {
    kicker: 'Theo dõi thay đổi liên quan',
    title: 'Tin công nghệ thuộc chủ đề này',
    lead: (name) =>
      `Những thay đổi công nghệ, tài liệu hoặc ghi chú phát hành có liên quan trực tiếp tới chủ đề ${name}, được tóm tắt ngắn gọn và dẫn nguồn để kiểm chứng.`,
    link: { label: 'Xem toàn bộ Tin công nghệ ↗', path: newsIndexPath() },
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
            <i aria-hidden="true" />
            <Link to="/topics">Chủ đề</Link>
            <i aria-hidden="true" />
            <span aria-current="page">{topic.name}</span>
          </nav>
          <div className="intro-grid">
            <div>
              <span className="eyebrow">Topic home</span>
              <h1 id="topic-title">{topic.name}</h1>
              {topic.description && <p className="lead">{topic.description}</p>}
            </div>
            <aside className="intro-aside">
              <span className="aside-label">{ASIDE_LABEL}</span>
              <p>{ASIDE_TEXT}</p>
            </aside>
          </div>
        </div>
      </section>

      {groups.length > 0 && (
        <div className="anchor-nav">
          <div className="shell anchor-row">
            <div className="anchor-copy">{ANCHOR_COPY}</div>
            <nav aria-label="Đi tới nhóm nội dung" className="anchor-links">
              {groups.map((group) => (
                <a key={group.key} href={`#${groupId(group.key)}`}>
                  {group.label}
                </a>
              ))}
            </nav>
          </div>
        </div>
      )}

      {groups.map((group) => (
        <TopicGroupSection key={group.key} group={group} topicName={topic.name}>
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
        <div className="shell">
          <div className="outro-inner">
            <div>
              <h2 id="topic-outro-title">Đi tiếp từ Topic này</h2>
              <p>{OUTRO_TEXT}</p>
              <div className="outro-actions">
                <Link className="button primary" to="/topics">
                  Mở Topic Hub
                </Link>
                <Link className="button" to="/search">
                  Tìm kiếm trong Ajarline
                </Link>
              </div>
            </div>
            <aside className="outro-side">
              <span>Ghi chú biên tập</span>
              <p>{OUTRO_NOTE}</p>
            </aside>
          </div>
        </div>
      </section>
    </div>
  )
}

function TopicGroupSection({
  group,
  topicName,
  children,
}: {
  group: TopicContentGroup
  topicName: string
  children: ReactNode
}) {
  const head = GROUP_HEADS[group.key]
  const titleId = `${groupId(group.key)}-title`

  return (
    <section aria-labelledby={titleId} className="section-shell" id={groupId(group.key)}>
      <div className="shell">
        <div className="section-head">
          <div>
            <span className="section-kicker">{head.kicker}</span>
            <h2 id={titleId}>{head.title}</h2>
            <p>{head.lead(topicName)}</p>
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
            <div>
              <div className="series-topline">
                <span>Series</span>
              </div>
              <h3>
                <ItemTitle item={item} />
              </h3>
              <p>{item.summary}</p>
              <div className="series-meta">
                <span>
                  <strong>Cập nhật:</strong> {formatReaderDate(item.updatedAt)}
                </span>
              </div>
            </div>
            <div className="series-bottom">
              <OtherTopicChips item={item} topicSlug={topicSlug} />
              <SeriesHomeLink item={item} />
            </div>
          </article>
        ))}
      </div>
      <aside aria-label="Cách bắt đầu với Topic này" className="series-side">
        <div className="side-item">
          <b>Bắt đầu nếu còn mới</b>
          <span>Đi từ Series để có ngữ cảnh nền tảng trước khi đọc những bài tách rời.</span>
          {firstPath && <Link to={firstPath}>Đi tới Series</Link>}
        </div>
        {readingGroup && (
          <div className="side-item">
            <b>Nếu chỉ cần một câu trả lời</b>
            <span>Xem các bài đọc bên dưới để đi thẳng vào từng vấn đề cụ thể.</span>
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
    return <span />
  }
  return (
    <ul className={['series-links', className].filter(Boolean).join(' ')} aria-label={`Chủ đề khác của ${item.title}`}>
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
    <Link className="section-link" to={path} aria-label={`Mở Series Home: ${item.title}`}>
      Mở Series Home ↗
    </Link>
  )
}

function readingContextOf(item: TopicContentItem): string {
  const trail = contextTrailOf(item)
  return trail === null ? 'Bài đọc độc lập' : `Trong series · ${trail}`
}

function ReadingList({ items, topicSlug }: { items: TopicContentItem[]; topicSlug: string }) {
  return (
    <div className="articles-zone">
      <ol className="reading-list">
        {items.map((item, index) => {
          const path = readerPathOf(item)
          const cta = item.type === 'module' ? 'Mở Module' : 'Đọc bài'
          return (
            <li key={item.id} className="reading-item">
              <div className="reading-index">{twoDigits(index + 1)}</div>
              <div>
                <div className="reading-context">{readingContextOf(item)}</div>
                <ItemTitle item={item} className="reading-title" />
                <p className="reading-desc">{item.summary}</p>
                <OtherTopicChips item={item} topicSlug={topicSlug} className="item-topics" />
              </div>
              {path && (
                <Link className="reading-cta" to={path} aria-label={`${cta}: ${item.title}`}>
                  {cta} ↗
                </Link>
              )}
            </li>
          )
        })}
      </ol>
    </div>
  )
}

function NewsZone({ items, topicSlug }: { items: TopicContentItem[]; topicSlug: string }) {
  return (
    <div className="news-zone">
      {items.map((item) => {
        const path = readerPathOf(item)
        return (
          <article key={item.id} className="news-item">
            <div>
              <div className="topline">
                <span>{item.topics.map((topic) => topic.name).join(' / ')}</span>
                <span>{formatReaderShortDate(item.publishedAt)}</span>
              </div>
              <h3>
                <ItemTitle item={item} />
              </h3>
              <p>{item.summary}</p>
              <OtherTopicChips item={item} topicSlug={topicSlug} className="item-topics" />
            </div>
            <div className="news-meta">
              {path && (
                <Link to={path} aria-label={`Đọc bản tin: ${item.title}`}>
                  Đọc bản tin ↗
                </Link>
              )}
            </div>
          </article>
        )
      })}
    </div>
  )
}
