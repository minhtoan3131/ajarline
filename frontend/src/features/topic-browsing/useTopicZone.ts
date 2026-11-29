import { useEffect, useState } from 'react'

import { isAbortError } from '../../shared/api/httpClient'
import { useHttpClient } from '../../shared/api/HttpClientContext'
import { fetchTopicContent, type TopicContentTypes } from './api/publicTopicApi'
import type { TopicContentItem } from './model/publicTopic'

export interface TopicZone {
  /** Items of every page loaded so far, in server order. */
  items: TopicContentItem[]
  hasMore: boolean
  /** Status of the latest request. Items already loaded stay when it fails. */
  status: 'loading' | 'ready' | 'failed'
  loadMore: () => void
  retry: () => void
}

interface Loaded {
  items: TopicContentItem[]
  hasMore: boolean
  pages: number
  status: TopicZone['status']
}

/**
 * Loads one zone of a Topic Home: the content of some types, page by page, each
 * page added after the ones before. The component that uses it must be
 * remounted when the Topic changes.
 */
export function useTopicZone(slug: string, types: TopicContentTypes): TopicZone {
  const client = useHttpClient()
  const [request, setRequest] = useState({ page: 0, attempt: 0 })
  const [loaded, setLoaded] = useState<Loaded>({ items: [], hasMore: false, pages: 0, status: 'loading' })

  useEffect(() => {
    const controller = new AbortController()
    setLoaded((current) => ({ ...current, status: 'loading' }))
    fetchTopicContent(client, slug, request.page, controller.signal, types).then(
      (content) => {
        if (controller.signal.aborted) {
          return
        }
        setLoaded((current) => {
          // Content can move between pages while the reader is on this page.
          const before = request.page === 0 ? [] : current.items
          const seen = new Set(before.map((item) => item.id))
          return {
            items: [...before, ...content.items.filter((item) => !seen.has(item.id))],
            hasMore: content.hasMore,
            pages: request.page + 1,
            status: 'ready',
          }
        })
      },
      (error: unknown) => {
        if (controller.signal.aborted || isAbortError(error)) {
          return
        }
        setLoaded((current) => ({ ...current, status: 'failed' }))
      },
    )
    return () => controller.abort()
  }, [client, slug, types, request])

  return {
    items: loaded.items,
    hasMore: loaded.hasMore,
    status: loaded.status,
    loadMore: () => setRequest(({ attempt }) => ({ page: loaded.pages, attempt: attempt + 1 })),
    retry: () => setRequest(({ page, attempt }) => ({ page, attempt: attempt + 1 })),
  }
}
