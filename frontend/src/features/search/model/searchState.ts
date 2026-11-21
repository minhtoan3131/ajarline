import type { SearchFailure } from './searchFailure'
import type { SearchResponse, SearchResult } from './searchResponse'

/** What a successful answer means for the screen. */
export type SearchView =
  | { kind: 'results' }
  | { kind: 'noResult'; filtered: boolean }
  | { kind: 'pastEnd' }

/** The state of one search, as the hook keeps it. */
export type SearchState =
  | { status: 'initial' }
  | { status: 'loading' }
  | { status: 'failed'; failure: SearchFailure }
  | { status: 'loaded'; view: SearchView; items: SearchResult[]; hasMore: boolean }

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
