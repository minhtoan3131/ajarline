import type { ApiError } from '../../../shared/api/httpClient'

/** The fields of a request body that hold Markdown. */
export type MarkdownFieldName = 'bodyMarkdown' | 'overviewMarkdown'

const IMAGE_ALT_REQUIRED = 'Mọi ảnh trong bài phải có mô tả (alt) trước khi xuất bản.'

/**
 * The text for the field when the server refused the images of its Markdown, or `null` when
 * the error is about something else. Each entry names one image, so the Admin can find it.
 */
export function markdownImageMessage(error: ApiError, field: MarkdownFieldName): string | null {
  if (error.status !== 422 || error.code !== 'VALIDATION_FAILED') {
    return null
  }
  const entries = error.errors.filter((entry) => entry.field === field)
  const notAllowed = entries.filter((entry) => entry.code === 'IMAGE_SOURCE_NOT_ALLOWED').map((entry) => entry.message)
  const missing = entries.filter((entry) => entry.code === 'MEDIA_NOT_FOUND').map((entry) => entry.message)
  const parts: string[] = []
  if (notAllowed.length > 0) {
    parts.push(`Chỉ dùng ảnh của thư viện. Ảnh không hợp lệ: ${notAllowed.join(', ')}.`)
  }
  if (missing.length > 0) {
    parts.push(`Ảnh không còn trong thư viện: ${missing.join(', ')}.`)
  }
  return parts.length === 0 ? null : parts.join(' ')
}

/** The text for the whole editor when an image has no alt. The server names the first image in `detail`. */
export function imageAltMessage(error: ApiError): string {
  return error.detail === null ? IMAGE_ALT_REQUIRED : `${IMAGE_ALT_REQUIRED} ${error.detail}`
}
