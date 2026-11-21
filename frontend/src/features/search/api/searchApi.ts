import type { HttpClient } from '../../../shared/api/httpClient'
import type { SearchQuery } from '../model/searchQuery'
import type { SearchResponse } from '../model/searchResponse'

const SEARCH_PATH = '/api/v1/search'

/** Results per page. The server accepts 1 to 50. */
export const SEARCH_PAGE_SIZE = 10

/**
 * Reads one page of the search results. `types` is sent as the Reader wrote
 * it, so the server can reject an unknown type.
 *
 * @throws ApiError with status 400 when a parameter is invalid
 */
export async function searchContent(
  client: HttpClient,
  query: SearchQuery,
  page: number,
  signal?: AbortSignal,
): Promise<SearchResponse> {
  const params = new URLSearchParams({ q: query.q })
  if (query.typesParam !== null) {
    params.set('types', query.typesParam)
  }
  params.set('page', String(page))
  params.set('size', String(SEARCH_PAGE_SIZE))
  const response = await client.request<SearchResponse>(`${SEARCH_PATH}?${params.toString()}`, { signal })
  return response.body
}
