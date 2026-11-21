import { ApiError } from '../../../shared/api/httpClient'

/**
 * Where a failed search is shown: at the query box, at the type filter, or as
 * a general message with a retry button.
 */
export type SearchFailure = 'query' | 'types' | 'general'

export function describeSearchFailure(error: unknown): SearchFailure {
  if (error instanceof ApiError && error.status === 400) {
    if (error.code === 'INVALID_SEARCH_QUERY') {
      return 'query'
    }
    if (error.code === 'INVALID_RESULT_TYPE') {
      return 'types'
    }
  }
  // Another 400 is a defect of the product, so it is never blamed on the Reader.
  return 'general'
}
