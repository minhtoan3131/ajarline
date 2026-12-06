import type { MediaRef } from './mediaRef'

/** The images of one content item, by id in lower case. The server sends it with the content. */
export type MediaDictionary = Readonly<Record<string, MediaRef>>

export const EMPTY_MEDIA: MediaDictionary = {}

/** The image with this id, or `undefined`. The id can be in any case; the keys are in lower case. */
export function lookupMedia(dictionary: MediaDictionary, id: string): MediaRef | undefined {
  const key = id.toLowerCase()
  // Own keys only: an id like "constructor" must not find a member of Object.
  return Object.hasOwn(dictionary, key) ? dictionary[key] : undefined
}
