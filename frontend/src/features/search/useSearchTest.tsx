import { act, renderHook, waitFor } from '@testing-library/react'
import type { ReactNode } from 'react'
import { describe, expect, it, vi } from 'vitest'

import { HttpClient } from '../../shared/api/httpClient'
import { HttpClientProvider } from '../../shared/api/HttpClientContext'
import { jsonResponse, problemResponse, StubApiServer } from '../../shared/api/testsupport/StubApiServer'
import { contentItem } from '../topic-browsing/fixture/publicTopicFixture'
import { searchApiPath, searchResponse } from './fixture/searchFixture'
import type { SearchQuery } from './model/searchQuery'
import type { SearchState } from './model/searchState'
import { useSearch } from './useSearch'

// One client for every render. A new client on each render would restart the request.
const CLIENT = new HttpClient()

function wrapper({ children }: { children: ReactNode }) {
  return <HttpClientProvider client={CLIENT}>{children}</HttpClientProvider>
}

function ok(body: unknown): Response {
  return new Response(JSON.stringify(body), { status: 200, headers: { 'Content-Type': 'application/json' } })
}

function itemIds(state: SearchState): string[] {
  return state.status === 'loaded' ? state.items.map((item) => item.id) : []
}

const JAVA: SearchQuery = { q: 'java', typesParam: null }

describe('useSearch', () => {
  it('useSearch_ShouldStayInitialAndSendNothing_WhenTheQueryIsEmpty', () => {
    const fetchSpy = vi.fn()
    vi.stubGlobal('fetch', fetchSpy)

    const { result } = renderHook(() => useSearch({ q: '', typesParam: null }), { wrapper })

    expect(result.current.state).toEqual({ status: 'initial' })
    expect(fetchSpy).not.toHaveBeenCalled()
  })

  it('useSearch_ShouldReturnLoaded_WhenTheServerFindsItems', async () => {
    new StubApiServer().on('GET', searchApiPath('java'), jsonResponse(200, searchResponse([contentItem()]))).install()

    const { result } = renderHook(() => useSearch(JAVA), { wrapper })

    expect(result.current.state).toEqual({ status: 'loading' })
    await waitFor(() =>
      expect(result.current.state).toMatchObject({ status: 'loaded', view: { kind: 'results' }, hasMore: false }),
    )
  })

  it('useSearch_ShouldReturnTypesFailure_WhenTheServerRejectsAType', async () => {
    new StubApiServer()
      .on('GET', searchApiPath('java', { types: 'abc' }), problemResponse(400, 'INVALID_RESULT_TYPE'))
      .install()

    const { result } = renderHook(() => useSearch({ q: 'java', typesParam: 'abc' }), { wrapper })

    await waitFor(() => expect(result.current.state).toEqual({ status: 'failed', failure: 'types' }))
  })

  it('useSearch_ShouldSearchAgain_WhenRetryIsCalledAfterAFailure', async () => {
    new StubApiServer()
      .on(
        'GET',
        searchApiPath('java'),
        problemResponse(500, 'INTERNAL_ERROR'),
        jsonResponse(200, searchResponse([contentItem()])),
      )
      .install()
    const { result } = renderHook(() => useSearch(JAVA), { wrapper })
    await waitFor(() => expect(result.current.state).toEqual({ status: 'failed', failure: 'general' }))

    act(() => result.current.retry())

    await waitFor(() => expect(result.current.state.status).toBe('loaded'))
  })

  it('useSearch_ShouldIgnoreOlderAnswer_WhenTheQueryChangesBeforeItArrives', async () => {
    let finishFirst: (response: Response) => void = () => {}
    const slowFirst = new Promise<Response>((resolve) => {
      finishFirst = resolve
    })
    const signals = new Map<string, AbortSignal | null | undefined>()
    vi.stubGlobal('fetch', (input: RequestInfo | URL, init?: RequestInit) => {
      const path = String(input)
      signals.set(path, init?.signal)
      if (path === searchApiPath('java')) {
        return slowFirst
      }
      if (path === searchApiPath('spring')) {
        return Promise.resolve(ok(searchResponse([contentItem({ id: 'spring-1', title: 'Spring' })])))
      }
      throw new Error(`Unexpected request in test: ${path}`)
    })
    const { result, rerender } = renderHook(({ query }) => useSearch(query), {
      wrapper,
      initialProps: { query: JAVA },
    })

    rerender({ query: { q: 'spring', typesParam: null } })
    await waitFor(() => expect(result.current.state.status).toBe('loaded'))
    await act(async () => {
      finishFirst(ok(searchResponse([contentItem({ id: 'java-1', title: 'Java' })])))
    })

    expect(signals.get(searchApiPath('java'))?.aborted).toBe(true)
    expect(itemIds(result.current.state)).toEqual(['spring-1'])
  })

  it('loadMore_ShouldAppendTheNextPage_WhenThereIsAnotherPage', async () => {
    new StubApiServer()
      .on('GET', searchApiPath('java'), jsonResponse(200, searchResponse([contentItem({ id: 'a' })], { hasMore: true })))
      .on(
        'GET',
        searchApiPath('java', { page: 1 }),
        jsonResponse(200, searchResponse([contentItem({ id: 'b' })], { page: 1 })),
      )
      .install()
    const { result } = renderHook(() => useSearch(JAVA), { wrapper })
    await waitFor(() => expect(result.current.state.status).toBe('loaded'))

    act(() => result.current.loadMore())

    await waitFor(() => expect(itemIds(result.current.state)).toEqual(['a', 'b']))
    expect(result.current.state).toMatchObject({ hasMore: false, lastPage: 1, more: 'idle' })
  })

  it('loadMore_ShouldKeepTheListAndAllowRetry_WhenTheNextPageFails', async () => {
    new StubApiServer()
      .on('GET', searchApiPath('java'), jsonResponse(200, searchResponse([contentItem({ id: 'a' })], { hasMore: true })))
      .on(
        'GET',
        searchApiPath('java', { page: 1 }),
        problemResponse(500, 'INTERNAL_ERROR'),
        jsonResponse(200, searchResponse([contentItem({ id: 'b' })], { page: 1 })),
      )
      .install()
    const { result } = renderHook(() => useSearch(JAVA), { wrapper })
    await waitFor(() => expect(result.current.state.status).toBe('loaded'))

    act(() => result.current.loadMore())
    await waitFor(() => expect(result.current.state).toMatchObject({ more: 'failed' }))

    expect(itemIds(result.current.state)).toEqual(['a'])
    act(() => result.current.loadMore())
    await waitFor(() => expect(itemIds(result.current.state)).toEqual(['a', 'b']))
  })

  it('loadMore_ShouldKeepTheListAndStopAsking_WhenTheNextPageIsEmpty', async () => {
    new StubApiServer()
      .on('GET', searchApiPath('java'), jsonResponse(200, searchResponse([contentItem({ id: 'a' })], { hasMore: true })))
      .on(
        'GET',
        searchApiPath('java', { page: 1 }),
        jsonResponse(200, searchResponse([], { page: 1, noRelevantResult: false })),
      )
      .install()
    const { result } = renderHook(() => useSearch(JAVA), { wrapper })
    await waitFor(() => expect(result.current.state.status).toBe('loaded'))

    act(() => result.current.loadMore())

    await waitFor(() => expect(result.current.state).toMatchObject({ hasMore: false, more: 'idle' }))
    expect(itemIds(result.current.state)).toEqual(['a'])
    expect(result.current.state).toMatchObject({ view: { kind: 'results' } })
  })

  it('loadMore_ShouldIgnoreTheAnswer_WhenTheQueryChangesBeforeItArrives', async () => {
    let finishMore: (response: Response) => void = () => {}
    const slowMore = new Promise<Response>((resolve) => {
      finishMore = resolve
    })
    vi.stubGlobal('fetch', (input: RequestInfo | URL) => {
      const path = String(input)
      if (path === searchApiPath('java')) {
        return Promise.resolve(ok(searchResponse([contentItem({ id: 'a' })], { hasMore: true })))
      }
      if (path === searchApiPath('java', { page: 1 })) {
        return slowMore
      }
      if (path === searchApiPath('spring')) {
        return Promise.resolve(ok(searchResponse([contentItem({ id: 'c' })])))
      }
      throw new Error(`Unexpected request in test: ${path}`)
    })
    const { result, rerender } = renderHook(({ query }) => useSearch(query), {
      wrapper,
      initialProps: { query: JAVA },
    })
    await waitFor(() => expect(result.current.state.status).toBe('loaded'))
    act(() => result.current.loadMore())

    rerender({ query: { q: 'spring', typesParam: null } })
    await waitFor(() => expect(itemIds(result.current.state)).toEqual(['c']))
    await act(async () => {
      finishMore(ok(searchResponse([contentItem({ id: 'b' })], { page: 1 })))
    })

    expect(itemIds(result.current.state)).toEqual(['c'])
  })
})
