/** How many swatch colors the Reader has (`--reader-swatch-1` to `-8` in app.css). */
export const TOPIC_SWATCH_COUNT = 8

/**
 * The swatch of a Topic: a number from 1 to TOPIC_SWATCH_COUNT, fixed by an
 * FNV-1a hash of its slug, so one Topic keeps its color on every page and load.
 * Two Topics can share a color; the name beside the swatch tells them apart.
 */
export function topicSwatchOf(slug: string): number {
  let hash = 0x811c9dc5
  for (const char of slug) {
    hash ^= char.charCodeAt(0)
    hash = Math.imul(hash, 0x01000193) >>> 0
  }
  return (hash % TOPIC_SWATCH_COUNT) + 1
}
