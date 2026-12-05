import { useEffect, useState } from 'react'

import { isAbortError } from '../../shared/api/httpClient'
import { useHttpClient } from '../../shared/api/HttpClientContext'
import { listMedia } from './api/adminMediaApi'
import type { MediaListQuery } from './model/mediaListState'
import type { MediaPage } from './types'

export type MediaListLoad = { status: 'loading' } | { status: 'found'; page: MediaPage } | { status: 'failed' }

/**
 * Loads one page of the library. The `query` object must stay the same object
 * while its values stay the same, or the page loads again on every render.
 */
export function useAdminMediaList(query: MediaListQuery): { load: MediaListLoad; reload: () => void } {
  const client = useHttpClient()
  const [attempt, setAttempt] = useState(0)
  const [load, setLoad] = useState<MediaListLoad>({ status: 'loading' })

  useEffect(() => {
    const controller = new AbortController()
    setLoad({ status: 'loading' })
    listMedia(client, query, controller.signal).then(
      (page) => {
        if (!controller.signal.aborted) {
          setLoad({ status: 'found', page })
        }
      },
      (error: unknown) => {
        if (controller.signal.aborted || isAbortError(error)) {
          return
        }
        setLoad({ status: 'failed' })
      },
    )
    return () => controller.abort()
  }, [client, query, attempt])

  return { load, reload: () => setAttempt((value) => value + 1) }
}
