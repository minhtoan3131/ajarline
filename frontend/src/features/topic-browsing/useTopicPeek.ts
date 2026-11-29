import { useEffect, useState } from 'react'

import { isAbortError } from '../../shared/api/httpClient'
import { useHttpClient } from '../../shared/api/HttpClientContext'
import { fetchTopicContent } from './api/publicTopicApi'
import type { TopicContentItem } from './model/publicTopic'

export type TopicPeekState =
  | { status: 'loading' }
  | { status: 'ready'; items: TopicContentItem[] }
  | { status: 'failed' }

/**
 * Loads the first page of content of one Topic for a quick look. The component
 * that uses it must be remounted when the Topic changes.
 */
export function useTopicPeek(slug: string): { state: TopicPeekState; retry: () => void } {
  const client = useHttpClient()
  const [attempt, setAttempt] = useState(0)
  const [state, setState] = useState<TopicPeekState>({ status: 'loading' })

  useEffect(() => {
    const controller = new AbortController()
    setState({ status: 'loading' })
    fetchTopicContent(client, slug, 0, controller.signal).then(
      (content) => {
        if (!controller.signal.aborted) {
          setState({ status: 'ready', items: content.items })
        }
      },
      (error: unknown) => {
        if (controller.signal.aborted || isAbortError(error)) {
          return
        }
        setState({ status: 'failed' })
      },
    )
    return () => controller.abort()
  }, [client, slug, attempt])

  return { state, retry: () => setAttempt((value) => value + 1) }
}
