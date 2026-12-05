/** Credit text and the page of the source. The URL can be null. */
export interface MediaCredit {
  text: string
  url: string | null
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
