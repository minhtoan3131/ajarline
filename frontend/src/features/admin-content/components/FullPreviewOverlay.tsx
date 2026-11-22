import type { ReactNode } from 'react'

import { AdminDialog } from '../../../shared/ui/AdminDialog'

export interface FullPreviewOverlayProps {
  /** Title of the dialog, for example "Xem trước bài viết". */
  title: string
  /** The preview of the current editor values. */
  children: ReactNode
  onClose: () => void
}

/**
 * Full-screen preview of the current editor values.
 * It does not change the URL, history, editor state or call the server.
 */
export function FullPreviewOverlay({ title, children, onClose }: FullPreviewOverlayProps) {
  return (
    <AdminDialog title={title} size="full" closeOnBackdrop closeLabel="Đóng xem trước" onClose={onClose}>
      {children}
    </AdminDialog>
  )
}
