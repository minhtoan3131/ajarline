import { useState } from 'react'

import type { MediaRef } from '../media/mediaRef'

export interface MediaImageProps {
  media: MediaRef
  /** The `sizes` attribute: how wide the picture is drawn. A raster image needs it to pick a variant. */
  sizes: string
  /** What a screen reader says. Empty for a decorative image, which is the default. */
  alt?: string
  /** An image above the fold should not wait until it scrolls into view. */
  eager?: boolean
  className?: string
  /** Called when the browser cannot load the image. */
  onFailed?: () => void
}

/**
 * An image of a `MediaRef`. It is decorative unless `alt` is given. A broken
 * image is hidden but keeps its box, so the card around it does not change shape.
 */
export function MediaImage({ media, sizes, alt = '', eager = false, className, onFailed }: MediaImageProps) {
  // The address that failed, so a new image in the same place is tried again.
  const [failedUrl, setFailedUrl] = useState<string | null>(null)
  const failed = failedUrl === media.url

  return (
    <img
      alt={alt}
      className={className}
      decoding="async"
      height={media.height}
      loading={eager ? 'eager' : 'lazy'}
      sizes={media.srcset === null ? undefined : sizes}
      src={media.url}
      srcSet={media.srcset ?? undefined}
      style={failed ? { visibility: 'hidden' } : undefined}
      width={media.width}
      onError={() => {
        setFailedUrl(media.url)
        onFailed?.()
      }}
    />
  )
}
