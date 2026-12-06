import { useContext, useState } from 'react'

import { lookupMedia } from '../../shared/media/mediaDictionary'
import type { MediaRef } from '../../shared/media/mediaRef'
import { MediaCredit } from '../../shared/ui/MediaCredit'
import { MediaImage } from '../../shared/ui/MediaImage'
import { MediaDictionaryContext } from './MediaDictionaryContext'
import { mediaIdOf } from './urlPolicy'

/** Width of the text column in pixels. A picture wider than this takes the whole main column. */
const TEXT_COLUMN_WIDTH = 820

const UNKNOWN_IN_PREVIEW = 'Chưa xem trước được ảnh này. Lưu để kiểm tra.'

/** Where the image is drawn. In `preview` an image that is not saved yet can be unknown. */
export type ImageMode = 'reading' | 'preview'

/** `block`: the image is alone in its paragraph. `inline`: it sits in a line of text. */
export type ImageLayout = 'block' | 'inline'

export interface ArticleImageProps {
  /** The source after the URL policy. It is missing when the policy dropped it. */
  src: string | undefined
  alt: string | undefined
  /** The Markdown title. It is the caption. */
  title: string | undefined
  layout: ImageLayout
  mode: ImageMode
}

/**
 * An image of the library inside Markdown. The alt comes from the Markdown, not from the
 * library: it describes this place of use. Any image that cannot be shown becomes a
 * fallback block with the alt, so the page never breaks.
 */
export function ArticleImage({ src, alt, title, layout, mode }: ArticleImageProps) {
  const dictionary = useContext(MediaDictionaryContext)
  // The image that failed to load, so a new image in the same place is tried again.
  const [failedId, setFailedId] = useState<string | null>(null)

  const id = src === undefined ? null : mediaIdOf(src)
  const media = id === null ? undefined : lookupMedia(dictionary, id)

  if (media === undefined || failedId === media.id) {
    const unknownInPreview = mode === 'preview' && id !== null && media === undefined
    const fallback = <ImageFallback text={fallbackText(alt, unknownInPreview)} />
    // An image alone in its paragraph replaces the paragraph, so the fallback needs its own block.
    return layout === 'block' ? <p>{fallback}</p> : fallback
  }

  const wide = layout === 'block' && media.width > TEXT_COLUMN_WIDTH
  const caption = title === undefined || title.trim() === '' ? null : title
  const hasCaption = caption !== null || media.credit !== null
  const picture = (
    <MediaImage
      alt={alt ?? ''}
      media={media}
      sizes={sizesOf(media, wide)}
      onFailed={() => setFailedId(media.id)}
    />
  )

  if (layout === 'inline') {
    return (
      <span className="md-figure md-figure-inline" role="figure">
        {picture}
        {hasCaption && (
          <span className="md-figcaption">
            {caption !== null && <span className="md-caption">{caption}</span>}
            <MediaCredit credit={media.credit} inline />
          </span>
        )}
      </span>
    )
  }
  return (
    <figure className={wide ? 'md-figure md-figure-wide' : 'md-figure'}>
      {picture}
      {hasCaption && (
        <figcaption className="md-figcaption">
          {caption !== null && <span className="md-caption">{caption}</span>}
          <MediaCredit credit={media.credit} />
        </figcaption>
      )}
    </figure>
  )
}

function ImageFallback({ text }: { text: string }) {
  return (
    <span className="md-image-fallback" role="img" aria-label={text}>
      {text}
    </span>
  )
}

function fallbackText(alt: string | undefined, unknownInPreview: boolean): string {
  if (unknownInPreview) {
    return UNKNOWN_IN_PREVIEW
  }
  return alt ? `Không thể hiển thị hình ảnh: ${alt}` : 'Không thể hiển thị hình ảnh'
}

/** How wide the picture is drawn, so a raster image loads the right variant. */
function sizesOf(media: MediaRef, wide: boolean): string {
  if (wide) {
    return '(min-width: 1320px) 900px, 100vw'
  }
  return `(min-width: 900px) ${Math.min(media.width, TEXT_COLUMN_WIDTH)}px, 100vw`
}
