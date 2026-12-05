import type { HttpClient } from '../../../shared/api/httpClient'
import type { MediaFormValues } from '../model/mediaForm'
import type { MediaListQuery } from '../model/mediaListState'
import { buildMediaFormData, toMediaPayload } from '../model/mediaPayload'
import type { MediaAdmin, MediaPage } from '../types'

const MEDIA_PATH = '/api/admin/v1/media'

/** Images per page. The server accepts 1 to 100. */
export const MEDIA_PAGE_SIZE = 24

function mediaPath(mediaId: string): string {
  return `${MEDIA_PATH}/${encodeURIComponent(mediaId)}`
}

/**
 * Reads one page of the library, newest image first. A filter with no value
 * is not sent. A page after the last one is a normal empty answer.
 */
export async function listMedia(client: HttpClient, query: MediaListQuery, signal?: AbortSignal): Promise<MediaPage> {
  const parts: string[] = []
  if (query.licenses.length > 0) {
    parts.push(`licenses=${query.licenses.join(',')}`)
  }
  if (query.q !== '') {
    parts.push(`q=${encodeURIComponent(query.q)}`)
  }
  parts.push(`page=${query.page}`, `pageSize=${MEDIA_PAGE_SIZE}`)
  const response = await client.request<MediaPage>(`${MEDIA_PATH}?${parts.join('&')}`, { signal })
  return response.body
}

/**
 * @throws ApiError 404 MEDIA_NOT_FOUND, 400 INVALID_UUID
 */
export async function getMedia(client: HttpClient, mediaId: string, signal?: AbortSignal): Promise<MediaAdmin> {
  const response = await client.request<MediaAdmin>(mediaPath(mediaId), { signal })
  return response.body
}

/** The stored image, and whether this call created it (201) or found it already there (200). */
export interface UploadResult {
  media: MediaAdmin
  created: boolean
}

/**
 * Uploads one image with its information in one request.
 * When the same image already exists the server answers 200 with the old one
 * and ignores the new information.
 *
 * @throws ApiError 413, 415, 422 (UNSUPPORTED_IMAGE_TYPE, IMAGE_UNREADABLE,
 *         IMAGE_TOO_LARGE_DIMENSIONS, SVG_NOT_ALLOWED, VALIDATION_FAILED)
 */
export async function uploadMedia(client: HttpClient, file: File, values: MediaFormValues): Promise<UploadResult> {
  const response = await client.request<MediaAdmin>(MEDIA_PATH, {
    method: 'POST',
    body: buildMediaFormData(file, values),
  })
  return { media: response.body, created: response.status === 201 }
}

/**
 * Replaces the five editable values. The last save wins; images have no ETag.
 *
 * @throws ApiError 404 MEDIA_NOT_FOUND, 422 VALIDATION_FAILED
 */
export async function updateMedia(client: HttpClient, mediaId: string, values: MediaFormValues): Promise<MediaAdmin> {
  const response = await client.request<MediaAdmin>(mediaPath(mediaId), {
    method: 'PUT',
    body: toMediaPayload(values),
  })
  return response.body
}

/**
 * Deletes an image that nothing uses. The server answers 204 without a body.
 *
 * @throws ApiError 404 MEDIA_NOT_FOUND, 409 MEDIA_IN_USE
 */
export async function deleteMedia(client: HttpClient, mediaId: string): Promise<void> {
  await client.request(mediaPath(mediaId), { method: 'DELETE' })
}
