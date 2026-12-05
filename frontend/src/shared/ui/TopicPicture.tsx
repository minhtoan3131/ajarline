import { topicPicture } from '../assets/illustrations'
import type { MediaRef } from '../media/mediaRef'
import { MediaImage } from './MediaImage'

export interface TopicPictureProps {
  /** The Topic, or `undefined` for content with no Topic. */
  topic: { slug: string; picture: MediaRef | null } | undefined
  /** The `sizes` attribute of a picture from the library. */
  sizes: string
  eager?: boolean
  /** Box of the template picture. A picture from the library brings its own. */
  width?: number
  height?: number
}

/**
 * The picture of a Topic: its own picture when it has one, else the fixed
 * drawing of its slug, else the shared template.
 */
export function TopicPicture({ topic, sizes, eager = false, width, height }: TopicPictureProps) {
  const picture = topic?.picture ?? null
  if (picture !== null) {
    return <MediaImage eager={eager} media={picture} sizes={sizes} />
  }
  return (
    <img
      alt=""
      decoding="async"
      height={height}
      loading={eager ? 'eager' : 'lazy'}
      src={topicPicture(topic?.slug ?? '')}
      width={width}
    />
  )
}
