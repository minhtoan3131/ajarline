import { useEffect, useState } from 'react'

import { isAbortError } from '../../shared/api/httpClient'
import { useHttpClient } from '../../shared/api/HttpClientContext'
import { searchContent } from './api/searchApi'
import { describeSearchFailure } from './model/searchFailure'
import type { SearchQuery } from './model/searchQuery'
import { viewOf, type SearchState } from './model/searchState'

/**
 * Searches for the query and returns the first page. An empty query sends
 * nothing. A new query cancels the one still running, so an old answer can
 * never replace a new one.
 */
export function useSearch(query: SearchQuery): { state: SearchState; retry: () => void } {
  const client = useHttpClient()
  const { q, typesParam } = query
  const [attempt, setAttempt] = useState(0)
  const [state, setState] = useState<SearchState>({ status: q === '' ? 'initial' : 'loading' })

  useEffect(() => {
    if (q === '') {
      setState({ status: 'initial' })
      return undefined
    }
    const controller = new AbortController()
    setState({ status: 'loading' })
    searchContent(client, { q, typesParam }, 0, controller.signal).then(
      (response) => {
        if (!controller.signal.aborted) {
          setState({
            status: 'loaded',
            view: viewOf(response, typesParam !== null),
            items: response.results,
            hasMore: response.hasMore,
          })
        }
      },
      (error: unknown) => {
        if (controller.signal.aborted || isAbortError(error)) {
          return
        }
        setState({ status: 'failed', failure: describeSearchFailure(error) })
      },
    )
    return () => controller.abort()
  }, [client, q, typesParam, attempt])

  return { state, retry: () => setAttempt((value) => value + 1) }
}
