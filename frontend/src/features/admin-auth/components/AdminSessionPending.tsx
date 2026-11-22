import { AdminStateBlock } from '../../../shared/ui/AdminStateBlock'

export interface AdminSessionPendingProps {
  status: 'checking' | 'unavailable'
  onRetry: () => void
}

/** Shown while the session is checked, or when the check could not finish. */
export function AdminSessionPending({ status, onRetry }: AdminSessionPendingProps) {
  if (status === 'checking') {
    return <AdminStateBlock kind="loading" text="Đang kiểm tra phiên đăng nhập…" />
  }
  return (
    <AdminStateBlock
      kind="error"
      text="Không kiểm tra được phiên đăng nhập do lỗi kết nối hoặc máy chủ."
      onRetry={onRetry}
    />
  )
}
