import { useState } from 'react'
import { Link, NavLink, Outlet, useNavigate } from 'react-router'

import {
  AdminSessionProvider,
  useAdminSession,
  type AdminSessionStatus,
} from '../features/admin-auth/AdminSessionContext'
import { CONTENT_INDEX_PATH } from '../features/admin-content/contentRoutes'
import { MEDIA_LIBRARY_PATH } from '../features/admin-media/mediaRoutes'

const BRAND_TEXT = 'Ajarline · Quản trị'
const NAV_LABEL = 'Điều hướng quản trị'
const SIGN_OUT_TEXT = 'Đăng xuất'
const SIGN_OUT_FAILED_TEXT = 'Không đăng xuất được do lỗi kết nối. Hãy thử lại.'
const SESSION_EXPIRED_TEXT =
  'Phiên đăng nhập đã hết hạn. Nội dung chưa lưu vẫn còn trên màn hình nhưng không lưu được nữa; hãy sao chép phần cần giữ rồi'
const SIGN_IN_AGAIN_TEXT = 'đăng nhập lại'

/** Groups of the sidebar, in the order of the information architecture. */
const NAV_GROUPS = [
  { label: 'Nội dung', link: { to: CONTENT_INDEX_PATH, text: 'Content' } },
  { label: 'Thư viện', link: { to: MEDIA_LIBRARY_PATH, text: 'Ảnh' } },
  { label: 'Tổ chức', link: { to: '/admin/topics', text: 'Topic' } },
  { label: 'Từ vựng truy hồi', link: { to: '/admin/concepts', text: 'Concept' } },
]

/** Admin frame. The session provider only exists inside this route tree. */
export function AdminLayout() {
  return (
    <AdminSessionProvider>
      <AdminFrame />
    </AdminSessionProvider>
  )
}

/** The sidebar shell is only for a signed-in Admin, also when the session has just expired. */
function showsShell(status: AdminSessionStatus): boolean {
  return status === 'signed-in' || status === 'expired'
}

function AdminFrame() {
  const session = useAdminSession()

  if (showsShell(session.status)) {
    return <AdminShell expired={session.status === 'expired'} />
  }
  return (
    <div className="admin-scope admin-centered">
      <div className="admin-centered-column">
        <span className="admin-brand">{BRAND_TEXT}</span>
        <main>
          <Outlet />
        </main>
      </div>
    </div>
  )
}

/**
 * Sidebar and content area. Both statuses of `showsShell` draw this same
 * element, so the page inside is not removed when the session expires.
 */
function AdminShell({ expired }: { expired: boolean }) {
  const session = useAdminSession()
  const navigate = useNavigate()
  const [signOutFailed, setSignOutFailed] = useState(false)

  async function signOut() {
    setSignOutFailed(false)
    try {
      await session.signOut()
      void navigate('/admin/login', { replace: true })
    } catch {
      setSignOutFailed(true)
    }
  }

  return (
    <div className="admin-scope admin-shell">
      <aside className="admin-sidebar">
        <div className="admin-sidebar-header">
          <Link to={CONTENT_INDEX_PATH} className="admin-brand">
            {BRAND_TEXT}
          </Link>
        </div>
        <AdminNavigation />
        <div className="admin-sidebar-footer">
          {!expired && (
            <button type="button" className="admin-button" onClick={() => void signOut()}>
              {SIGN_OUT_TEXT}
            </button>
          )}
          {signOutFailed && (
            <p className="admin-sidebar-error" role="alert">
              {SIGN_OUT_FAILED_TEXT}
            </p>
          )}
        </div>
      </aside>
      <main className="admin-main">
        {expired && (
          <p className="admin-notice admin-notice-warning" role="alert">
            {SESSION_EXPIRED_TEXT} <Link to="/admin/login">{SIGN_IN_AGAIN_TEXT}</Link>.
          </p>
        )}
        <Outlet />
      </main>
    </div>
  )
}

/**
 * Links to the Admin screens, grouped like the information architecture.
 * Content has the Content Index. Organization has Topic.
 * Retrieval Vocabulary has Concept and is kept apart from Topic.
 */
function AdminNavigation() {
  return (
    <nav className="admin-nav" aria-label={NAV_LABEL}>
      {NAV_GROUPS.map((group) => (
        <div key={group.label} className="admin-nav-section">
          <span className="admin-nav-group">{group.label}</span>
          <NavLink to={group.link.to} className="admin-nav-link">
            {group.link.text}
          </NavLink>
        </div>
      ))}
    </nav>
  )
}
