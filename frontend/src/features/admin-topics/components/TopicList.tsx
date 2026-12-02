import { useId } from 'react'

import type { TopicAdminItem } from '../model/topic'

const LIST_TITLE = 'Danh sách Topic'

interface TopicListProps {
  topics: TopicAdminItem[]
  editDisabled: boolean
  onEdit: (topic: TopicAdminItem) => void
}

/** Card with the Topics. An inactive Topic stays in the list, marked as turned off. */
export function TopicList({ topics, editDisabled, onEdit }: TopicListProps) {
  const titleId = useId()

  return (
    <div className="admin-entity-card">
      <div className="admin-entity-bar">
        <p id={titleId} className="admin-entity-title">
          {LIST_TITLE}
        </p>
        <span className="admin-entity-count">{countLabel(topics.length)}</span>
      </div>
      {topics.length === 0 ? (
        <p className="admin-status">Chưa có Topic nào.</p>
      ) : (
        <table className="admin-entity-table" role="table" aria-labelledby={titleId}>
          <thead role="rowgroup">
            <tr role="row">
              <th scope="col" role="columnheader">Tên</th>
              <th scope="col" role="columnheader">Slug</th>
              <th scope="col" role="columnheader">Trạng thái</th>
              <th scope="col" role="columnheader">
                <span className="admin-visually-hidden">Thao tác</span>
              </th>
            </tr>
          </thead>
          <tbody role="rowgroup">
            {topics.map((topic) => (
              <tr key={topic.id} role="row">
                <td role="cell">
                  <strong className="admin-entity-name">{topic.name}</strong>
                  <p className="admin-entity-description">{topic.description ?? 'Không có mô tả.'}</p>
                </td>
                <td role="cell">
                  <code>{topic.slug}</code>
                </td>
                <td role="cell">
                  <ActiveBadge active={topic.active} />
                </td>
                <td role="cell">
                  <button
                    type="button"
                    className="admin-button"
                    disabled={editDisabled}
                    aria-label={`Sửa Topic ${topic.name}`}
                    onClick={() => onEdit(topic)}
                  >
                    Sửa
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  )
}

function countLabel(count: number): string {
  return `${count} mục`
}

function ActiveBadge({ active }: { active: boolean }) {
  return (
    <span className={`admin-badge ${active ? 'admin-badge-active' : 'admin-badge-inactive'}`}>
      {active ? 'Đang bật' : 'Đã tắt'}
    </span>
  )
}
