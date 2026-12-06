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
  const notAllowed = entries.filter((entry) => entry.code === 'IMAGE_SOURCE_NOT_ALLOWED')
  const missing = entries.filter((entry) => entry.code === 'MEDIA_NOT_FOUND')
  const parts: string[] = []
  if (notAllowed.length > 0) {
    parts.push(`Chỉ dùng ảnh của thư viện.${listOf(' Ảnh không hợp lệ', notAllowed)}`)
  }
  if (missing.length > 0) {
    parts.push(`Ảnh không còn trong thư viện.${listOf(' Ảnh bị thiếu', missing)}`)
  }
  return parts.length === 0 ? null : parts.join(' ')
}

/** The text for the whole editor when an image has no alt. The server does not say which image. */
export function imageAltMessage(): string {
  return `${IMAGE_ALT_REQUIRED} Tìm đoạn có dạng ![](media:…) trong ô Markdown và điền mô tả vào giữa dấu ngoặc vuông.`
}

/** The label and the images of the entries, or nothing when the server gave no image. */
function listOf(label: string, entries: { message: string }[]): string {
  const sources = entries.map((entry) => sourceOf(entry.message)).filter((source) => source !== null)
  return sources.length === 0 ? '' : `${label}: ${sources.join(', ')}.`
}

/** The image in a server message such as "This image source is not allowed: <image>". */
function sourceOf(message: string): string | null {
  const separator = message.indexOf(': ')
  return separator === -1 ? null : message.slice(separator + 2).replace(/\.$/, '')
}
