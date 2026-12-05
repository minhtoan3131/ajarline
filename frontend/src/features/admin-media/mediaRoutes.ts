import { mediaListSearch, type MediaListQuery } from './model/mediaListState'

/** Admin route of the media library. */
export const MEDIA_LIBRARY_PATH = '/admin/media'

/** Admin route of the media library with this query. */
export function mediaLibraryPath(query: MediaListQuery): string {
  return MEDIA_LIBRARY_PATH + mediaListSearch(query)
}

/** Admin route of one image. */
export function mediaDetailPath(mediaId: string): string {
  return `${MEDIA_LIBRARY_PATH}/${encodeURIComponent(mediaId)}`
}
