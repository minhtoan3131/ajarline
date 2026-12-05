import { Link } from 'react-router'

import { mediaDetailPath } from '../mediaRoutes'
import { formatBytes } from '../model/mediaFormat'
import { MEDIA_LICENSE_LABELS, type MediaAdmin } from '../types'
import { MediaPreview } from './MediaPreview'

const GRID_SIZES = '(max-width: 40rem) 50vw, 13rem'

/** The images of one page, newest first as the server sent them. */
export function MediaGrid({ items }: { items: MediaAdmin[] }) {
  return (
    <ul className="media-grid">
      {items.map((media) => (
        <li key={media.id} className="media-card">
          <Link to={mediaDetailPath(media.id)} className="media-card-link">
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
          </Link>
        </li>
      ))}
    </ul>
  )
}
