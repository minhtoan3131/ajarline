import { useEffect, useRef, useState } from 'react'

import { isAbortError } from '../../shared/api/httpClient'
import { useHttpClient } from '../../shared/api/HttpClientContext'
import { searchContent } from './api/searchApi'
import { describeSearchFailure } from './model/searchFailure'
import type { SearchQuery } from './model/searchQuery'
import { viewOf, withMorePage, type SearchState } from './model/searchState'

/**
 * Searches for the query and returns the pages loaded so far. An empty query
 * sends nothing. A new query cancels the requests still running, so an old
 * answer can never replace or extend a new one.
 */
export function useSearch(query: SearchQuery): {
  state: SearchState
  retry: () => void
  loadMore: () => void
} {
  const client = useHttpClient()
  const { q, typesParam } = query
  const [attempt, setAttempt] = useState(0)
  const [state, setState] = useState<SearchState>({ status: q === '' ? 'initial' : 'loading' })
  const moreRequest = useRef<AbortController | null>(null)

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
            lastPage: 0,
            more: 'idle',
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
    return () => {
      controller.abort()
      moreRequest.current?.abort()
    }
  }, [client, q, typesParam, attempt])

  function loadMore() {
    if (state.status !== 'loaded' || !state.hasMore || state.more === 'loading') {
      return
    }
    const nextPage = state.lastPage + 1
    const controller = new AbortController()
    moreRequest.current = controller
    setState({ ...state, more: 'loading' })
    searchContent(client, { q, typesParam }, nextPage, controller.signal).then(
      (response) => {
        if (controller.signal.aborted) {
          return
        }
        setState((current) =>
          current.status === 'loaded'
            ? { ...current, ...withMorePage(current.items, response), lastPage: nextPage, more: 'idle' }
            : current,
        )
      },
      (error: unknown) => {
        if (controller.signal.aborted || isAbortError(error)) {
          return
        }
        // The list that is already shown stays. Only the next page failed.
        setState((current) => (current.status === 'loaded' ? { ...current, more: 'failed' } : current))
      },
    )
  }

  return { state, retry: () => setAttempt((value) => value + 1), loadMore }
}
