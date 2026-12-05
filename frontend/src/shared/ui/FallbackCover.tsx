import type { ReactNode } from 'react'

import type { MediaRef } from '../media/mediaRef'
import { MediaCredit } from './MediaCredit'
import { MediaImage } from './MediaImage'
import { TopicPicture } from './TopicPicture'

/** How wide a card cover is drawn: the card width on a phone, 400 px in a grid. */
const COVER_SIZES = '(max-width: 40rem) 100vw, 400px'

interface FallbackCoverProps {
  /** The cover of the content, or `null` when it has none. */
  cover: MediaRef | null
  /** The first Topic of the content. Content with no Topic gets the shared template. */
  topic: { slug: string; picture: MediaRef | null } | undefined
  /** Labels laid over the cover. */
  children?: ReactNode
}

/**
 * The cover of a card. A real cover fills the frame and shows its credit. With
 * none, the picture of the first Topic sits against the right edge, with the
 * wall and floor carried on to the left by CSS (ajarline-kb ux/illustration.md §4).
 */
export function FallbackCover({ cover, topic, children }: FallbackCoverProps) {
  if (cover !== null) {
    return (
      <div className="cover cover--photo">
        <MediaImage media={cover} sizes={COVER_SIZES} />
        <MediaCredit credit={cover.credit} overlay />
        {children}
      </div>
    )
  }
  return (
    <div className="cover cover--fallback">
      <TopicPicture height={240} sizes="240px" topic={topic} width={240} />
      {children}
    </div>
  )
}
