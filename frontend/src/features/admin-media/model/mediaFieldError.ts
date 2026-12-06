import type { ApiError } from '../../../shared/api/httpClient'

/** The field names the server uses for an image in a request body. */
export type MediaFieldName = 'coverMediaId' | 'pictureMediaId'

export const MEDIA_MISSING_MESSAGE = 'Ảnh này không còn trong thư viện. Hãy chọn ảnh khác hoặc bỏ ảnh.'

/** True when the server says the image of this field is not in the library. */
export function isMediaMissing(error: ApiError, field: MediaFieldName): boolean {
  return (
    error.status === 422 &&
    error.code === 'VALIDATION_FAILED' &&
    error.errors.some((entry) => entry.field === field && entry.code === 'MEDIA_NOT_FOUND')
  )
}
