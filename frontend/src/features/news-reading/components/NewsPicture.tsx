import { topicPicture } from '../../../shared/assets/illustrations'
import type { PublicTopicRef } from '../../topic-browsing/model/publicTopic'

/** Label on the picture of a News item that has no Topic. */
const NO_TOPIC_LABEL = 'Tin công nghệ'

/**
 * The picture of a News item. The API carries no photo yet (slices/ROADMAP.md
 * §11), so it is made from the drawing of the first Topic on a night frame. It
 * is decoration: the title and the Topics carry the meaning.
 */
export function NewsPicture({ topics, eager = false }: { topics: PublicTopicRef[]; eager?: boolean }) {
  const topic = topics[0]
  return (
    <figure aria-hidden="true" className="news-picture">
      <img alt="" decoding="async" loading={eager ? 'eager' : 'lazy'} src={topicPicture(topic?.slug ?? '')} />
      <span className="news-picture-label">{topic?.name ?? NO_TOPIC_LABEL}</span>
    </figure>
  )
}
