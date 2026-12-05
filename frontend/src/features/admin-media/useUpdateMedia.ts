import { useState } from 'react'

import { useHttpClient } from '../../shared/api/HttpClientContext'
import { updateMedia } from './api/adminMediaApi'
import type { MediaFailure } from './model/mediaFailure'
import type { MediaFormValues } from './model/mediaForm'
import type { MediaAdmin } from './types'
import { useMediaFailure } from './useMediaFailure'

export type UpdateOutcome = { status: 'saved'; media: MediaAdmin } | { status: 'failed'; failure: MediaFailure }

export interface UpdateController {
  readonly pending: boolean
  update(mediaId: string, values: MediaFormValues): Promise<UpdateOutcome>
}

/** Saves the five editable values. A failure comes back as a value, never as an exception. */
export function useUpdateMedia(): UpdateController {
  const client = useHttpClient()
  const toFailure = useMediaFailure()
  const [pending, setPending] = useState(false)

  async function update(mediaId: string, values: MediaFormValues): Promise<UpdateOutcome> {
    setPending(true)
    try {
      return { status: 'saved', media: await updateMedia(client, mediaId, values) }
    } catch (error) {
      return { status: 'failed', failure: toFailure(error) }
    } finally {
      setPending(false)
    }
  }

  return { pending, update }
}
