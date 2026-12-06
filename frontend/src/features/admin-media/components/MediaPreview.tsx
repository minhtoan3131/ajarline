import { useState } from 'react'

import type { MediaRef } from '../../../shared/media/mediaRef'

export interface MediaPreviewProps {
  /** An image of the library, or a `MediaRef` that has no alt of its own. */
  media: Pick<MediaRef, 'url' | 'srcset' | 'width' | 'height'> & { altDefault?: string | null }
  /** The `sizes` attribute: how wide the picture is drawn, so the browser picks a variant. */
  sizes: string
  /** An image above the fold should not wait until it scrolls into view. */
  eager?: boolean
}

export function MediaPreview({ media, sizes, eager = false }: MediaPreviewProps) {
  const [failed, setFailed] = useState(false)

  if (failed) {
    return <p className="media-preview-failed">Không tải được ảnh.</p>
  }
  return (
    <img
      src={media.url}
      srcSet={media.srcset ?? undefined}
      sizes={sizes}
      width={media.width}
      height={media.height}
      alt={media.altDefault ?? ''}
      loading={eager ? 'eager' : 'lazy'}
      onError={() => setFailed(true)}
    />
  )
}
