import type { PublicTopicRef } from '../../topic-browsing/model/publicTopic'
import type { MediaRef } from '../../../shared/media/mediaRef'

/** One public Series as the Index row shows it. */
export interface SeriesSummary {
  id: string
  slug: string
  title: string
  /** Every public Series has a summary, so the contract never sends null. */
  summary: string
  /** `null` when the Series has no cover of its own. */
  cover: MediaRef | null
  topics: PublicTopicRef[]
  /** ISO-8601 instants. The contract always sends both. */
  publishedAt: string
  updatedAt: string
}

/**
 * One page of public Series. There is no total; `hasMore` says whether a next
 * page exists.
 */
export interface SeriesCollectionPage {
  page: number
  hasMore: boolean
  items: SeriesSummary[]
}
