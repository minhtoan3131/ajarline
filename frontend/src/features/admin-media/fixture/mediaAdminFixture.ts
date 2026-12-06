import type { MediaAdmin, MediaPage } from '../types'

export const MEDIA_PATH = '/api/admin/v1/media'
export const MEDIA_ID = '5b0e7d52-3c61-4e0a-8f43-9a2d1c6b7e08'
export const OTHER_MEDIA_ID = '0d4c8a91-72be-4f35-b6a0-1e9f3c5d7a42'

const RASTER_SHA256 = 'ab' + '0'.repeat(62)
const SVG_SHA256 = 'cd' + '1'.repeat(62)

export function mediaPath(mediaId: string): string {
  return `${MEDIA_PATH}/${mediaId}`
}

/** First page of the library with no filter, as the app asks for it. */
export const FIRST_MEDIA_PAGE_PATH = `${MEDIA_PATH}?page=0&pageSize=24`

/** A JPEG photo from someone else: it has a credit and a srcset. */
export function rasterMedia(changes: Partial<MediaAdmin> = {}): MediaAdmin {
  return {
    id: MEDIA_ID,
    url: `/media/ab/${RASTER_SHA256}-w960.webp`,
    srcset:
      `/media/ab/${RASTER_SHA256}-w480.webp 480w, ` +
      `/media/ab/${RASTER_SHA256}-w960.webp 960w, ` +
      `/media/ab/${RASTER_SHA256}-w1600.webp 1600w`,
    width: 4000,
    height: 3000,
    credit: { text: 'Lan Anh', url: 'https://example.com/lan-anh' },
    kind: 'RASTER',
    originalMime: 'image/jpeg',
    bytes: 2_400_000,
    sha256: RASTER_SHA256,
    license: 'CC_BY',
    sourceUrl: 'https://example.com/lan-anh',
    altDefault: 'Bàn làm việc có đèn',
    note: null,
    variantPolicy: 'v1',
    usages: [],
    createdAt: '2026-12-05T02:00:00Z',
    updatedAt: '2026-12-05T02:00:00Z',
    ...changes,
  }
}

/** An SVG image of the owner: no srcset, no credit, no alt. */
export function svgMedia(changes: Partial<MediaAdmin> = {}): MediaAdmin {
  return rasterMedia({
    id: OTHER_MEDIA_ID,
    url: `/media/cd/${SVG_SHA256}.svg`,
    srcset: null,
    width: 800,
    height: 600,
    credit: null,
    kind: 'SVG',
    originalMime: 'image/svg+xml',
    bytes: 3_200,
    sha256: SVG_SHA256,
    license: 'OWN',
    sourceUrl: null,
    altDefault: null,
    ...changes,
  })
}

/** Body of the list endpoint for one page that holds all the given images. */
export function mediaPage(...items: MediaAdmin[]): MediaPage {
  return { items, page: 0, pageSize: 24, totalItems: items.length, totalPages: items.length === 0 ? 0 : 1 }
}
