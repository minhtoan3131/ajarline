import type { CSSProperties } from 'react'
import { Link } from 'react-router'

import { illustrations } from '../../../shared/assets/illustrations'
import { TopicPicture } from '../../../shared/ui/TopicPicture'
import { formatReaderShortDate } from '../../../shared/lib/formatReaderDate'
import { ArrowRightIcon } from '../../../shared/ui/ArrowRightIcon'
import type { PublicTopicRef, TopicContentItem } from '../model/publicTopic'
import { contextTrailOf, readerPathOf } from '../model/topicContentGroups'
import { topicHomePath } from '../topicRoutes'
import { useTopicPeek } from '../useTopicPeek'

/** How many items of each kind a quick look shows. */
const PER_KIND = 3

const KINDS = [
  { key: 'series', label: 'Series và Module', picture: illustrations.spotModule, types: ['series', 'module'] },
  { key: 'article', label: 'Bài viết', picture: illustrations.spotArticle, types: ['article'] },
  { key: 'news', label: 'Tin công nghệ', picture: illustrations.spotNews, types: ['news'] },
]

/** Where an item sits, in words. */
function noteOf(item: TopicContentItem): string {
  if (item.type === 'series') {
    return 'Series'
  }
  const trail = contextTrailOf(item)
  if (item.type === 'module') {
    return trail === null ? 'Module' : `Module trong ${trail}`
  }
  return trail === null ? 'Bài viết độc lập' : `Bài trong ${trail}`
}

/**
 * A wide strip under the row of one Topic card, with the first few items of the
 * Topic by kind. It asks the server only when it opens. A kind with no item
 * does not show, and no counts are shown.
 *
 * @param notch distance from the left edge of the strip to the middle of its card
 */
export function TopicPeek({
  topic,
  notch,
  onClose,
}: {
  topic: PublicTopicRef
  notch: number
  onClose: () => void
}) {
  const { state, retry } = useTopicPeek(topic.slug)

  return (
    <li className="topic-peek" style={{ '--notch': `${notch}px` } as CSSProperties}>
      <section aria-label={`Xem nhanh: ${topic.name}`} id="topic-peek">
        <div className="topic-peek-head">
          <TopicPicture height={52} sizes="52px" topic={topic} width={52} />
          <div>
            <h3>{topic.name}</h3>
            <p>Vài nội dung đầu trong chủ đề, theo từng loại.</p>
          </div>
          <div className="topic-peek-actions">
            <Link className="reader-button reader-button-night" to={topicHomePath(topic.slug)}>
              Mở chủ đề
              <ArrowRightIcon />
            </Link>
            <button aria-label="Đóng xem nhanh" className="topic-peek-close" type="button" onClick={onClose}>
              ×
            </button>
          </div>
        </div>

        {state.status === 'loading' && (
          <div className="topic-peek-wait" role="status">
            <span className="visually-hidden">Đang tải nội dung của {topic.name}…</span>
            <span aria-hidden="true" />
            <span aria-hidden="true" />
            <span aria-hidden="true" />
          </div>
        )}
        {state.status === 'failed' && (
          <div className="topic-peek-fail" role="alert">
            <p>Không tải được nội dung của chủ đề này.</p>
            <button className="button-line" type="button" onClick={retry}>
              Thử lại
            </button>
          </div>
        )}
        {state.status === 'ready' && <PeekGroups items={state.items} />}
      </section>
    </li>
  )
}

function PeekGroups({ items }: { items: TopicContentItem[] }) {
  const groups = KINDS.map((kind) => ({
    ...kind,
    items: items.filter((item) => kind.types.includes(item.type)).slice(0, PER_KIND),
  })).filter((group) => group.items.length > 0)

  if (groups.length === 0) {
    return <p className="topic-peek-fail">Chủ đề này chưa có nội dung công khai.</p>
  }
  return (
    <div className="topic-peek-groups">
      {groups.map((group) => (
        <section className={`topic-peek-group is-${group.key}`} key={group.key}>
          <h4>
            <img alt="" height="36" src={group.picture} width="36" />
            {group.label}
          </h4>
          <ul>
            {group.items.map((item) => {
              const path = readerPathOf(item)
              const body = (
                <>
                  <b>{item.title}</b>
                  <small>
                    {item.type === 'news' ? (
                      <time dateTime={item.publishedAt}>{formatReaderShortDate(item.publishedAt)}</time>
                    ) : (
                      noteOf(item)
                    )}
                  </small>
                </>
              )
              return <li key={item.id}>{path === null ? body : <Link to={path}>{body}</Link>}</li>
            })}
          </ul>
        </section>
      ))}
    </div>
  )
}
