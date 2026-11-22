import type { PublicTopic, TopicContentItem, TopicContentPage } from '../model/publicTopic'
import {
  contextTrailOf,
  groupTopicContent,
  readerPathOf,
  type TopicContentGroup,
  type TopicContentGroupKey,
} from '../model/topicContentGroups'
import { topicHomePath } from '../topicRoutes'
import { Link } from 'react-router'
import { Pagination } from '../../../shared/ui/Pagination'
import { ReaderBreadcrumb, type BreadcrumbItem } from '../../../shared/ui/ReaderBreadcrumb'
import { ReaderPageHeader } from '../../../shared/ui/ReaderPageHeader'
import { ReaderStateBlock } from '../../../shared/ui/ReaderStateBlock'
import { TopicChips } from './TopicChips'

/** Heading id of a group. The group index links to it. */
function groupHeadingId(key: TopicContentGroupKey): string {
  return `topic-group-${key}`
}

/**
 * Topic Home. It shows only groups that have items on this page and links an
 * item only when the Reader has a page for its type.
 */
export function TopicHomeView({ topic, content }: { topic: PublicTopic; content: TopicContentPage }) {
  const groups = groupTopicContent(content.items)
  const path: BreadcrumbItem[] = [
    { label: 'Chủ đề', path: '/topics' },
    { label: topic.name, path: topicHomePath(topic.slug) },
  ]

  return (
    <section className="reader-browse" aria-labelledby="topic-home-title">
      <title>{`${topic.name} · Ajarline`}</title>
      <ReaderBreadcrumb items={path} />
      <ReaderPageHeader title={topic.name} titleId="topic-home-title" lead={topic.description || undefined} />
      {groups.length === 0 ? (
        <ReaderStateBlock kind="empty" text="Trang này không còn nội dung.">
          <Link to={topicHomePath(topic.slug)}>Về trang đầu</Link>
        </ReaderStateBlock>
      ) : (
        <>
          <nav className="reader-topic-toc" aria-label="Đi tới nhóm nội dung">
            <ul>
              {groups.map((group) => (
                <li key={group.key}>
                  <a href={`#${groupHeadingId(group.key)}`}>{group.label}</a>
                </li>
              ))}
            </ul>
          </nav>
          {groups.map((group) => (
            <TopicContentGroupView key={group.key} group={group} topicSlug={topic.slug} />
          ))}
          <Pagination
            page={content.page}
            hasMore={content.hasMore}
            pathOf={(target) => topicHomePath(topic.slug, target)}
          />
        </>
      )}
    </section>
  )
}

function TopicContentGroupView({ group, topicSlug }: { group: TopicContentGroup; topicSlug: string }) {
  const headingId = groupHeadingId(group.key)
  return (
    <section className="reader-content-group" aria-labelledby={headingId}>
      <h2 id={headingId}>{group.label}</h2>
      <ul className="reader-content-list">
        {group.items.map((item) => (
          <TopicContentEntry key={item.id} item={item} topicSlug={topicSlug} />
        ))}
      </ul>
    </section>
  )
}

function TopicContentEntry({ item, topicSlug }: { item: TopicContentItem; topicSlug: string }) {
  const path = readerPathOf(item)
  const trail = contextTrailOf(item)
  // The Topic being viewed would repeat on every row, so only the others show.
  const otherTopics = item.topics.filter((other) => other.slug !== topicSlug)

  return (
    <li className="reader-content-entry">
      {trail && <p className="reader-content-context">{trail}</p>}
      <h3>{path === null ? item.title : <Link to={path}>{item.title}</Link>}</h3>
      <p className="reader-content-summary">{item.summary}</p>
      <TopicChips topics={otherTopics} label={`Chủ đề khác của ${item.title}`} />
    </li>
  )
}
