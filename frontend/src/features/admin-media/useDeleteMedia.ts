import { useState } from 'react'

import { useHttpClient } from '../../shared/api/HttpClientContext'
import { deleteMedia } from './api/adminMediaApi'
import type { MediaFailure } from './model/mediaFailure'
import { useMediaFailure } from './useMediaFailure'

export type DeleteOutcome = { status: 'deleted' } | { status: 'failed'; failure: MediaFailure }

export interface DeleteController {
  readonly pending: boolean
  remove(mediaId: string): Promise<DeleteOutcome>
}

/** Deletes an image that nothing uses. A failure comes back as a value, never as an exception. */
export function useDeleteMedia(): DeleteController {
  const client = useHttpClient()
  const toFailure = useMediaFailure()
  const [pending, setPending] = useState(false)

  async function remove(mediaId: string): Promise<DeleteOutcome> {
    setPending(true)
    try {
      await deleteMedia(client, mediaId)
      return { status: 'deleted' }
    } catch (error) {
      return { status: 'failed', failure: toFailure(error) }
    } finally {
      setPending(false)
    }
  }

  return { pending, remove }
}
