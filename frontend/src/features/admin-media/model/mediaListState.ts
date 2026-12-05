import { pageFromQuery } from '../../../shared/lib/pageFromQuery'
import { MEDIA_LICENSES, type MediaLicense, type MediaPage } from '../types'

/** Longest search text the server accepts. */
export const MAX_MEDIA_SEARCH_LENGTH = 300

/** What the Admin asks for. An empty list means "no filter on this". */
export interface MediaListQuery {
  licenses: MediaLicense[]
  q: string
  /** Starts at 0, like the server. */
  page: number
}

export const NO_MEDIA_FILTER: MediaListQuery = { licenses: [], q: '', page: 0 }

/** Keeps the known licenses of `wanted`, once each, in the order of `MEDIA_LICENSES`. */
function inOrder(wanted: readonly string[]): MediaLicense[] {
  return MEDIA_LICENSES.filter((license) => wanted.includes(license))
}

/**
 * Reads the query from the page URL. An unknown value is dropped and a
 * missing one takes its default.
 */
export function parseMediaListQuery(params: URLSearchParams): MediaListQuery {
  const licenses = params.get('licenses')
  return {
    licenses: inOrder(licenses === null ? [] : licenses.split(',')),
    q: (params.get('q') ?? '').trim().slice(0, MAX_MEDIA_SEARCH_LENGTH).trim(),
    page: pageFromQuery(params.get('page')),
  }
}

/**
 * Writes the query as the search part of the page URL, with a leading `?`.
 * A default value is left out, so the default query gives an empty string.
 */
export function mediaListSearch(query: MediaListQuery): string {
  const parts: string[] = []
  const licenses = inOrder(query.licenses)
  if (licenses.length > 0) {
    parts.push(`licenses=${licenses.join(',')}`)
  }
  if (query.q !== '') {
    parts.push(`q=${encodeURIComponent(query.q)}`)
  }
  if (query.page > 0) {
    parts.push(`page=${query.page}`)
  }
  return parts.length === 0 ? '' : `?${parts.join('&')}`
}

export function isMediaFiltered(query: MediaListQuery): boolean {
  return query.licenses.length > 0 || query.q !== ''
}

/** Why the library shows no image. */
export type MediaEmptyKind = 'library-empty' | 'no-match' | 'past-end'

/**
 * Tells why a page has no image, or `null` when it has images.
 * A page after the last one is checked first: it can never be an empty library.
 */
export function describeMediaEmpty(query: MediaListQuery, page: MediaPage): MediaEmptyKind | null {
  if (page.items.length > 0) {
    return null
  }
  if (query.page > 0) {
    return 'past-end'
  }
  return isMediaFiltered(query) ? 'no-match' : 'library-empty'
}
