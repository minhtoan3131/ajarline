import { useCallback, useEffect, useState } from 'react'

import { ApiError, isAbortError } from '../../shared/api/httpClient'
import { useHttpClient } from '../../shared/api/HttpClientContext'
import { getMedia } from './api/adminMediaApi'
import type { MediaAdmin } from './types'

export type MediaLoad =
  | { status: 'loading' }
  | { status: 'found'; media: MediaAdmin }
  | { status: 'not-found' }
  | { status: 'failed' }

function isMissing(error: unknown): boolean {
  return error instanceof ApiError && (error.status === 404 || (error.status === 400 && error.code === 'INVALID_UUID'))
}

/** Loads one image. After a save, `replace` puts the stored image in place without loading again. */
export function useAdminMedia(mediaId: string): {
  load: MediaLoad
  replace: (media: MediaAdmin) => void
  reload: () => void
} {
  const client = useHttpClient()
  const [attempt, setAttempt] = useState(0)
  const [load, setLoad] = useState<MediaLoad>({ status: 'loading' })

  useEffect(() => {
    const controller = new AbortController()
    setLoad({ status: 'loading' })
    getMedia(client, mediaId, controller.signal).then(
      (media) => {
        if (!controller.signal.aborted) {
          setLoad({ status: 'found', media })
        }
      },
      (error: unknown) => {
        if (controller.signal.aborted || isAbortError(error)) {
          return
        }
        setLoad(isMissing(error) ? { status: 'not-found' } : { status: 'failed' })
      },
    )
    return () => controller.abort()
  }, [client, mediaId, attempt])

  const replace = useCallback((media: MediaAdmin) => setLoad({ status: 'found', media }), [])
  const reload = useCallback(() => setAttempt((value) => value + 1), [])
  return { load, replace, reload }
}
