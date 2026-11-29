import { useEffect, useState } from 'react'

import { ApiError, isAbortError } from '../../shared/api/httpClient'
import { useHttpClient } from '../../shared/api/HttpClientContext'
import { fetchPublicTopic } from './api/publicTopicApi'
import type { PublicTopic } from './model/publicTopic'

export type TopicHomeState =
  | { status: 'loading' }
  | { status: 'found'; topic: PublicTopic }
  | { status: 'not-found' }
  | { status: 'failed' }

/**
 * Loads a public Topic. A missing Topic and a Topic without public content
 * share one not-found state. The content loads zone by zone (useTopicZone).
 */
export function useTopicHome(slug: string): { state: TopicHomeState; retry: () => void } {
  const client = useHttpClient()
  const [attempt, setAttempt] = useState(0)
  const [state, setState] = useState<TopicHomeState>({ status: 'loading' })

  useEffect(() => {
    const controller = new AbortController()
    setState({ status: 'loading' })
    fetchPublicTopic(client, slug, controller.signal).then(
      (topic) => {
        if (!controller.signal.aborted) {
          setState({ status: 'found', topic })
        }
      },
      (error: unknown) => {
        if (controller.signal.aborted || isAbortError(error)) {
          return
        }
        const notFound = error instanceof ApiError && error.status === 404
        setState(notFound ? { status: 'not-found' } : { status: 'failed' })
      },
    )
    return () => controller.abort()
  }, [client, slug, attempt])

  return { state, retry: () => setAttempt((value) => value + 1) }
}
