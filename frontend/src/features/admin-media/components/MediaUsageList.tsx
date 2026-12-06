import { Link } from 'react-router'

import { contentIndexPath } from '../../admin-content/contentRoutes'
import { NO_FILTER } from '../../admin-content/model/contentIndexQuery'
import { TOPIC_MANAGEMENT_PATH } from '../../admin-topics/topicAdminRoutes'
import type { MediaUsage, MediaUsageKind } from '../types'

const USAGE_KIND_LABELS: Record<MediaUsageKind, string> = {
  COVER: 'Bìa',
  TOPIC_PICTURE: 'Hình Chủ đề',
  BODY: 'Trong bài',
}

/**
 * Where the Admin can remove the image from this place. A cover or an image in a text can
 * belong to more than one type of content and the usage does not say which, so they open the
 * content list filtered by title. A Topic is edited in a dialog of its list.
 */
function usagePath(usage: MediaUsage): string | null {
  switch (usage.kind) {
    case 'COVER':
      return contentIndexPath({ ...NO_FILTER, types: ['series', 'news'], q: usage.title })
    case 'TOPIC_PICTURE':
      return TOPIC_MANAGEMENT_PATH
    case 'BODY':
      return contentIndexPath({ ...NO_FILTER, q: usage.title })
  }
}

export function MediaUsageList({ usages }: { usages: readonly MediaUsage[] }) {
  if (usages.length === 0) {
    return <p className="admin-status">Chưa có chỗ nào dùng ảnh này.</p>
  }
  return (
    <ul className="media-usage-list">
      {usages.map((usage, index) => {
        const path = usagePath(usage)
        return (
          <li key={index}>
            <span className="admin-badge">{USAGE_KIND_LABELS[usage.kind]}</span>{' '}
            {path === null ? usage.title : <Link to={path}>{usage.title}</Link>}
          </li>
        )
      })}
    </ul>
  )
}
