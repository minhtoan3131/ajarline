import type { MediaUsage, MediaUsageKind } from '../types'

const USAGE_KIND_LABELS: Record<MediaUsageKind, string> = {
  COVER: 'Bìa',
  TOPIC_PICTURE: 'Hình Chủ đề',
  BODY: 'Trong bài',
}

export function MediaUsageList({ usages }: { usages: readonly MediaUsage[] }) {
  if (usages.length === 0) {
    return <p className="admin-status">Chưa có chỗ nào dùng ảnh này.</p>
  }
  return (
    <ul className="media-usage-list">
      {usages.map((usage, index) => (
        <li key={index}>
          <span className="admin-badge">{USAGE_KIND_LABELS[usage.kind]}</span> {usage.title}
        </li>
      ))}
    </ul>
  )
}
