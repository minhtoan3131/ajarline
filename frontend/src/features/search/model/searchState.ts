import type { SearchFailure } from './searchFailure'
import type { SearchResponse, SearchResult } from './searchResponse'

/** What a successful answer means for the screen. */
export type SearchView =
  | { kind: 'results' }
  | { kind: 'noResult'; filtered: boolean }
  | { kind: 'pastEnd' }

/** The state of loading the next page of a list that is already shown. */
export type SearchMore = 'idle' | 'loading' | 'failed'

/** The state of one search, as the hook keeps it. */
export type SearchState =
  | { status: 'initial' }
  | { status: 'loading' }
  | { status: 'failed'; failure: SearchFailure }
  | {
      status: 'loaded'
      view: SearchView
      items: SearchResult[]
      hasMore: boolean
      lastPage: number
      more: SearchMore
    }

/**
 * Chooses the view of a 200 answer from the results and `noRelevantResult`
 * together. An empty page that is not "no relevant result" is a page past the
 * end, and it must not use the no-result text. `degraded` changes nothing here.
 */
export function viewOf(response: SearchResponse, filtered: boolean): SearchView {
  if (response.results.length > 0) {
    return { kind: 'results' }
  }
  return response.noRelevantResult ? { kind: 'noResult', filtered } : { kind: 'pastEnd' }
}

/**
 * Adds a later page to the list that is shown. Nothing is replaced or removed.
 * An empty page ends the list, because the content changed since the last
 * page: the list stays and there is no next page to ask for.
 */
export function withMorePage(
  items: SearchResult[],
  response: SearchResponse,
): { items: SearchResult[]; hasMore: boolean } {
  return {
    items: [...items, ...response.results],
    hasMore: response.results.length > 0 && response.hasMore,
  }
}
