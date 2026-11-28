import type { ReactNode } from 'react'

import { topicPicture } from '../assets/illustrations'

interface FallbackCoverProps {
  /** The first Topic of the content. Content with no Topic gets the shared template. */
  topicSlug: string | undefined
  /** Labels laid over the cover. */
  children?: ReactNode
}

/**
 * Stand-in cover of content that has no cover of its own (ajarline-kb
 * ux/illustration.md §4): the picture of its first Topic against the right
 * edge, with the wall and floor carried on to the left by CSS.
 */
export function FallbackCover({ topicSlug, children }: FallbackCoverProps) {
  return (
    <div className="cover cover--fallback">
      <img alt="" decoding="async" height="240" loading="lazy" src={topicPicture(topicSlug ?? '')} width="240" />
      {children}
    </div>
  )
}
