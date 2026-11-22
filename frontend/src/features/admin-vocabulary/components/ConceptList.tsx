import { useId } from 'react'

import type { ConceptAdminItem } from '../model/concept'

const LIST_TITLE = 'Danh sách Concept'

interface ConceptListProps {
  concepts: ConceptAdminItem[]
  editDisabled: boolean
  onEdit: (concept: ConceptAdminItem) => void
}

/** Card with the Concepts. An inactive Concept stays in the list, marked as turned off. */
export function ConceptList({ concepts, editDisabled, onEdit }: ConceptListProps) {
  const titleId = useId()

  return (
    <div className="admin-entity-card">
      <div className="admin-entity-bar">
        <p id={titleId} className="admin-entity-title">
          {LIST_TITLE}
        </p>
        <span className="admin-entity-count">{countLabel(concepts.length)}</span>
      </div>
      {concepts.length === 0 ? (
        <p className="admin-status">Chưa có Concept nào. Bấm “Tạo Concept” để thêm Concept đầu tiên.</p>
      ) : (
        <table className="admin-entity-table" aria-labelledby={titleId}>
          <thead>
            <tr>
              <th scope="col">Key</th>
              <th scope="col">Tên</th>
              <th scope="col">Trạng thái</th>
              <th scope="col">Expression</th>
              <th scope="col">
                <span className="admin-visually-hidden">Thao tác</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {concepts.map((concept) => (
              <tr key={concept.id}>
                <td>
                  <code>{concept.key}</code>
                </td>
                <td>
                  <strong className="admin-entity-name">{concept.displayName}</strong>
                </td>
                <td>
                  <ActiveBadge active={concept.active} />
                </td>
                <td>{concept.expressions.length}</td>
                <td>
                  <button
                    type="button"
                    className="admin-button"
                    disabled={editDisabled}
                    aria-label={`Sửa Concept ${concept.displayName}`}
                    onClick={() => onEdit(concept)}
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
