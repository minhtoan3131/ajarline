import type { MediaRef } from './mediaRef'

const RASTER_PREFIX = '/media/ab/ab00000000000000000000000000000000000000000000000000000000000000'

/** A photo from someone else: it has a credit and a srcset. */
export function rasterRef(changes: Partial<MediaRef> = {}): MediaRef {
  return {
    id: '5b0e7d52-3c61-4e0a-8f43-9a2d1c6b7e08',
    url: `${RASTER_PREFIX}-w960.webp`,
    srcset: `${RASTER_PREFIX}-w480.webp 480w, ${RASTER_PREFIX}-w960.webp 960w, ${RASTER_PREFIX}-w1600.webp 1600w`,
    width: 4000,
    height: 3000,
    credit: { text: 'Lan Anh', url: 'https://example.com/lan-anh' },
    ...changes,
  }
}

/** A drawing of the owner: no srcset, no credit. */
export function svgRef(changes: Partial<MediaRef> = {}): MediaRef {
  return {
    id: '0d4c8a91-72be-4f35-b6a0-1e9f3c5d7a42',
    url: '/media/cd/cd11111111111111111111111111111111111111111111111111111111111111.svg',
    srcset: null,
    width: 120,
    height: 120,
    credit: null,
    ...changes,
  }
}
