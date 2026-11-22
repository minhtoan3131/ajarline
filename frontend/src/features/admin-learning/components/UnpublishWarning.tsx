import { useId, useRef, useState, type ReactNode } from 'react'

import { AdminDialog } from '../../../shared/ui/AdminDialog'

/**
 * Tells the Admin that unpublishing changes only this content. The levels
 * below keep their own status. Cancel has the focus when the dialog opens.
 */
export function UnpublishWarning({ onConfirm, onCancel }: { onConfirm: () => void; onCancel: () => void }) {
  const descriptionId = useId()
  const cancelRef = useRef<HTMLButtonElement>(null)

  return (
    <AdminDialog
      title="Gỡ xuất bản?"
      role="alertdialog"
      size="small"
      descriptionId={descriptionId}
      initialFocus={cancelRef}
      onClose={onCancel}
    >
      <p id={descriptionId} className="admin-dialog-message">
        Gỡ xuất bản chỉ đổi trạng thái của nội dung này. Các cấp bên dưới (Module, bài viết) giữ nguyên trạng thái
        xuất bản của chúng.
      </p>
      <div className="admin-dialog-actions">
        <button ref={cancelRef} type="button" className="admin-button" onClick={onCancel}>
          Huỷ
        </button>
        <button type="button" className="admin-button admin-button-primary" onClick={onConfirm}>
          Vẫn gỡ xuất bản
        </button>
      </div>
    </AdminDialog>
  )
}

/**
 * Connects the warning to `PublicationControls`: `confirm` opens the dialog
 * and resolves with the Admin's answer. Render `warning` once in the editor.
 */
export function useUnpublishWarning(): { confirm: () => Promise<boolean>; warning: ReactNode } {
  const [answer, setAnswer] = useState<((confirmed: boolean) => void) | null>(null)

  function confirm(): Promise<boolean> {
    // The updater form stores the resolve function itself, not its result.
    return new Promise<boolean>((resolve) => setAnswer(() => resolve))
  }

  function settle(confirmed: boolean) {
    answer?.(confirmed)
    setAnswer(null)
  }

  return {
    confirm,
    warning: answer === null ? null : <UnpublishWarning onConfirm={() => settle(true)} onCancel={() => settle(false)} />,
  }
}
