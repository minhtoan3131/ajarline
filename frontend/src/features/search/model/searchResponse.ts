import type { PublicContentType, TopicContentItem } from '../../topic-browsing/model/publicTopic'

/** One search result. It has the same shape as an item of a Topic Home page. */
export type SearchResult = TopicContentItem

/**
 * One page of search results. There is no total; `hasMore` says whether a next
 * page exists. `noRelevantResult` is about the whole search, not this page.
 */
export interface SearchResponse {
  query: string
  filters: { types: PublicContentType[] }
  page: number
  size: number
  hasMore: boolean
  noRelevantResult: boolean
  degraded: boolean
  results: SearchResult[]
}
