import { AdminStateBlock } from '../../shared/ui/AdminStateBlock'

export function AdminNotFoundPage() {
  return (
    <section>
      <h1>Không tìm thấy trang quản trị</h1>
      <AdminStateBlock kind="empty" text="Đường dẫn này không tồn tại trong khu quản trị." />
    </section>
  )
}
