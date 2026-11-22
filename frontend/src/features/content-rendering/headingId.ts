/** Every heading id made by the renderer starts with this prefix. */
export const HEADING_ID_PREFIX = 'h-'

const EMPTY_SLUG = 'muc'

/**
 * Turns the text of a heading into an id: lower case, no accents, words
 * joined by "-". Text without a letter or a digit gives "h-muc".
 * It never throws, whatever the text is.
 */
export function headingSlug(text: string): string {
  const slug = text
    .normalize('NFD')
    .replace(/\p{M}/gu, '')
    .toLowerCase()
    .replace(/đ/g, 'd')
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')

  return `${HEADING_ID_PREFIX}${slug === '' ? EMPTY_SLUG : slug}`
}
