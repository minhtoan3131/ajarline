import { useCallback } from 'react'

import { useAdminSession } from '../admin-auth/AdminSessionContext'
import { toMediaFailure, type MediaFailure } from './model/mediaFailure'

/** Returns the function that turns a failed media request into what the screen shows. */
export function useMediaFailure(): (error: unknown) => MediaFailure {
  const session = useAdminSession()

  return useCallback(
    (error: unknown) => {
      const failure = toMediaFailure(error)
      if (failure.kind === 'session-renewed') {
        // The old token is no longer valid. Get a new one so the next try works.
        void session.renewCsrfToken().catch(() => undefined)
      }
      return failure
    },
    [session],
  )
}
