import { useState } from 'react'

import { useHttpClient } from '../../shared/api/HttpClientContext'
import { uploadMedia, type UploadResult } from './api/adminMediaApi'
import type { MediaFailure } from './model/mediaFailure'
import type { MediaFormValues } from './model/mediaForm'
import { useMediaFailure } from './useMediaFailure'

export type UploadOutcome = { status: 'uploaded'; result: UploadResult } | { status: 'failed'; failure: MediaFailure }

export interface UploadController {
  readonly pending: boolean
  upload(file: File, values: MediaFormValues): Promise<UploadOutcome>
}

/** Runs one upload at a time. A failure comes back as a value, never as an exception. */
export function useUploadMedia(): UploadController {
  const client = useHttpClient()
  const toFailure = useMediaFailure()
  const [pending, setPending] = useState(false)

  async function upload(file: File, values: MediaFormValues): Promise<UploadOutcome> {
    setPending(true)
    try {
      return { status: 'uploaded', result: await uploadMedia(client, file, values) }
    } catch (error) {
      return { status: 'failed', failure: toFailure(error) }
    } finally {
      setPending(false)
    }
  }

  return { pending, upload }
}
