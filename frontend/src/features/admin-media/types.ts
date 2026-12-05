/** License of an image. The order is the order of the filter and the form. */
export const MEDIA_LICENSES = ['OWN', 'CC0', 'UNSPLASH', 'CC_BY', 'CC_BY_SA', 'PERMISSION'] as const

export type MediaLicense = (typeof MEDIA_LICENSES)[number]

export const MEDIA_LICENSE_LABELS: Record<MediaLicense, string> = {
  OWN: 'Ảnh của mình',
  CC0: 'CC0',
  UNSPLASH: 'Unsplash',
  CC_BY: 'CC BY',
  CC_BY_SA: 'CC BY-SA',
  PERMISSION: 'Được cho phép',
}

export type MediaKind = 'RASTER' | 'SVG'

export type MediaUsageKind = 'COVER' | 'TOPIC_PICTURE' | 'BODY'

/** Credit text and the page of the source. The URL can be null. */
export interface MediaCredit {
  text: string
  url: string | null
}

/** One place that uses an image. Only the id that fits the kind has a value. */
export interface MediaUsage {
  kind: MediaUsageKind
  contentId: string | null
  topicId: string | null
  title: string
}

/** What every screen needs to show an image. It has no alt: the alt belongs to the place of use. */
export interface MediaRef {
  id: string
  /** Address for `src`: the 960 variant of a raster image, or the SVG file. */
  url: string
  /** `null` for SVG. */
  srcset: string | null
  width: number
  height: number
  /** `null` when the image has no credit text. */
  credit: MediaCredit | null
}

/** One image as the Admin API returns it. */
export interface MediaAdmin extends MediaRef {
  kind: MediaKind
  originalMime: string
  bytes: number
  sha256: string
  license: MediaLicense
  /** Source page of the image. It can be set even when `credit` is null. */
  sourceUrl: string | null
  altDefault: string | null
  note: string | null
  variantPolicy: string
  usages: MediaUsage[]
  createdAt: string
  updatedAt: string
}

/** One page of the library. `page` starts at 0. */
export interface MediaPage {
  items: MediaAdmin[]
  page: number
  pageSize: number
  totalItems: number
  totalPages: number
}

/**
 * The five editable values as the server wants them: every key is always
 * present, and `null` means empty. Upload and update use the same shape.
 */
export interface MediaPayload {
  license: MediaLicense | null
  credit: string | null
  sourceUrl: string | null
  altDefault: string | null
  note: string | null
}

export function isMediaLicense(value: string): value is MediaLicense {
  return (MEDIA_LICENSES as readonly string[]).includes(value)
}
