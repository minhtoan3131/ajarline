import type { MediaRef } from '../../../shared/media/mediaRef'
import { MediaCredit } from '../../../shared/ui/MediaCredit'
import { MediaImage } from '../../../shared/ui/MediaImage'
import { TopicPicture } from '../../../shared/ui/TopicPicture'
import type { PublicTopicRef } from '../../topic-browsing/model/publicTopic'

/** Label on the picture of a News item that has no Topic. */
const NO_TOPIC_LABEL = 'Tin công nghệ'

/** How wide a News picture is drawn: the page width on a phone, up to 720 px. */
const NEWS_SIZES = '(max-width: 40rem) 100vw, 720px'

export interface NewsPictureProps {
  /** The cover of the News item, or `null` when it has none. */
  cover: MediaRef | null
  topics: PublicTopicRef[]
  eager?: boolean
}

/**
 * The picture of a News item. With no cover, it is made from the drawing of the
 * first Topic on a night frame. Both are decoration: the title and the Topics
 * carry the meaning.
 */
export function NewsPicture({ cover, topics, eager = false }: NewsPictureProps) {
  if (cover !== null) {
    return (
      <figure className="news-picture news-picture--photo">
        <MediaImage eager={eager} media={cover} sizes={NEWS_SIZES} />
        <MediaCredit credit={cover.credit} overlay />
      </figure>
    )
  }
  const topic = topics[0]
  return (
    <figure aria-hidden="true" className="news-picture">
      <TopicPicture eager={eager} sizes="240px" topic={topic} />
      <span className="news-picture-label">{topic?.name ?? NO_TOPIC_LABEL}</span>
    </figure>
  )
}
