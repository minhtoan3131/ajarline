import { useState } from 'react'

export interface MediaDeleteControlProps {
  deleting: boolean
  disabled: boolean
  onDelete: () => void
}

export function MediaDeleteControl({ deleting, disabled, onDelete }: MediaDeleteControlProps) {
  const [confirming, setConfirming] = useState(false)

  if (deleting) {
    return (
      <button type="button" className="admin-button" disabled>
        Đang xóa…
      </button>
    )
  }
  if (!confirming) {
    return (
      <button type="button" className="admin-button admin-button-danger" disabled={disabled} onClick={() => setConfirming(true)}>
        Xóa ảnh
      </button>
    )
  }
  return (
    <div className="admin-delete-confirm" role="group" aria-label="Xác nhận xóa ảnh">
      <p>
        Xóa ảnh này khỏi thư viện? Không hoàn tác được trên giao diện. File gốc và các cỡ ảnh vẫn nằm trên ổ lưu trữ
        khoảng 35 ngày rồi mới được dọn.
      </p>
      <button
        type="button"
        className="admin-button admin-button-danger"
        onClick={() => {
          // Collapse the question first, so a failed delete leaves the plain button.
          setConfirming(false)
          onDelete()
        }}
      >
        Xác nhận xóa
      </button>
      <button type="button" className="admin-button" onClick={() => setConfirming(false)}>
        Giữ lại
      </button>
    </div>
  )
}
