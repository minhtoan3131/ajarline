import type { PublicTopicRef } from '../../topic-browsing/model/publicTopic'
import type { MediaRef } from '../../../shared/media/mediaRef'
import type { MediaDictionary } from '../../../shared/media/mediaDictionary'

/** Where a News item came from. Only `publishedAt` can be null. */
export interface NewsSource {
  name: string
  url: string
  /** The date the source published it. It is null when the source gave none. */
  publishedAt: string | null
}

/**
 * Fields of the public News response that the reading page renders.
 *
 * The wire response also has `type`, which the page does not use. A News
 * item has no series, module or previous/next item.
 */
export interface PublicNews {
  id: string
  slug: string
  title: string
  summary: string
  cover: MediaRef | null
  bodyMarkdown: string
  /** The images of the body, by id. It is empty when the body has none. */
  media: MediaDictionary
  topics: PublicTopicRef[]
  source: NewsSource
  /** When Ajarline first published the item. */
  publishedAt: string
  updatedAt: string
}
