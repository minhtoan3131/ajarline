import type { SearchResponse, SearchResult } from '../model/searchResponse'

/** Request exactly as the Reader sends it, with the parameters in this order. */
export function searchApiPath(q: string, options: { types?: string; page?: number } = {}): string {
  const params = new URLSearchParams({ q })
  if (options.types !== undefined) {
    params.set('types', options.types)
  }
  params.set('page', String(options.page ?? 0))
  params.set('size', '10')
  return `/api/v1/search?${params.toString()}`
}

/** Body of one search answer. With no result, `noRelevantResult` is true unless a test says otherwise. */
export function searchResponse(
  results: SearchResult[],
  changes: Partial<Omit<SearchResponse, 'results'>> = {},
): SearchResponse {
  return {
    query: 'java',
    filters: { types: [] },
    page: 0,
    size: 10,
    hasMore: false,
    noRelevantResult: results.length === 0,
    degraded: false,
    results,
    ...changes,
  }
}
