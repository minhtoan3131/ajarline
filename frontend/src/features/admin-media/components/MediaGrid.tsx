import { Link } from 'react-router'

import { mediaDetailPath } from '../mediaRoutes'
import { formatBytes } from '../model/mediaFormat'
import { MEDIA_LICENSE_LABELS, type MediaAdmin } from '../types'
import { MediaPreview } from './MediaPreview'

const GRID_SIZES = '(max-width: 40rem) 50vw, 13rem'

export interface MediaGridProps {
  items: MediaAdmin[]
  /** With it, a card chooses the image. Without it, a card opens the page of the image. */
  onSelect?: (media: MediaAdmin) => void
}

/** The images of one page, newest first as the server sent them. */
export function MediaGrid({ items, onSelect }: MediaGridProps) {
  return (
    <ul className="media-grid">
      {items.map((media) => {
        const card = (
          <>
            <div className="media-card-thumb">
              <MediaPreview media={media} sizes={GRID_SIZES} />
            </div>
            <div className="media-card-meta">
              <span className="media-card-alt">{media.altDefault ?? 'Chưa có alt mặc định'}</span>
              <span className="media-card-facts">
                <span className="admin-badge">{MEDIA_LICENSE_LABELS[media.license]}</span>{' '}
                {media.kind === 'SVG' ? 'SVG' : 'WebP'} · {media.width} × {media.height} · {formatBytes(media.bytes)}
              </span>
            </div>
          </>
        )
        return (
          <li key={media.id} className="media-card">
            {onSelect === undefined ? (
              <Link to={mediaDetailPath(media.id)} className="media-card-link">
                {card}
              </Link>
            ) : (
              <button
                type="button"
                className="media-card-link"
                aria-label={`Chọn ảnh: ${media.altDefault ?? 'chưa có alt mặc định'}`}
                onClick={() => onSelect(media)}
              >
                {card}
              </button>
            )}
          </li>
        )
      })}
    </ul>
  )
}
