import { useEffect, useState } from 'react'
import { Link, NavLink, Outlet, useLocation } from 'react-router'

import { ReaderFooter } from './ReaderFooter'

/** Hub pages use the wide column. Reading pages keep the narrow one. */
const WIDE_PATHS = new Set(['/', '/topics', '/series', '/news', '/search'])

/**
 * Reader frame. The navigation links only to destinations that exist and
 * never to the Admin area.
 */
export function ReaderLayout() {
  const { pathname } = useLocation()
  const [menuOpen, setMenuOpen] = useState(false)

  useEffect(() => {
    if (!menuOpen) {
      return undefined
    }
    const closeOnEscape = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        setMenuOpen(false)
      }
    }
    document.addEventListener('keydown', closeOnEscape)
    return () => document.removeEventListener('keydown', closeOnEscape)
  }, [menuOpen])

  const closeMenu = () => setMenuOpen(false)

  return (
    <div className="reader-scope">
      <header className="reader-header">
        <div className="reader-shell reader-header-bar">
          <Link to="/" className="reader-brand" onClick={closeMenu}>
            <span className="reader-brand-mark" aria-hidden="true" />
            <span>Ajarline</span>
          </Link>
          <button
            type="button"
            className="reader-menu-toggle"
            aria-controls="reader-primary-nav"
            aria-expanded={menuOpen}
            aria-label={menuOpen ? 'Đóng menu' : 'Mở menu'}
            onClick={() => setMenuOpen((open) => !open)}
          >
            <span />
            <span />
          </button>
          <nav
            id="reader-primary-nav"
            className={menuOpen ? 'reader-nav is-open' : 'reader-nav'}
            aria-label="Điều hướng chính"
          >
            {/* "end": without it "/" would match every Reader URL. */}
            <NavLink to="/" end className="reader-nav-link" onClick={closeMenu}>
              Trang chủ
            </NavLink>
            <NavLink to="/topics" className="reader-nav-link" onClick={closeMenu}>
              Chủ đề
            </NavLink>
            <NavLink to="/series" className="reader-nav-link" onClick={closeMenu}>
              Series
            </NavLink>
            <NavLink to="/news" className="reader-nav-link" onClick={closeMenu}>
              Tin công nghệ
            </NavLink>
            <NavLink to="/search" className="reader-nav-link" onClick={closeMenu}>
              Tìm kiếm
            </NavLink>
            <NavLink to="/about" className="reader-nav-link" onClick={closeMenu}>
              Về Ajarline
            </NavLink>
          </nav>
        </div>
      </header>
      <main className={WIDE_PATHS.has(pathname) ? 'reader-main reader-main-wide' : 'reader-main'}>
        <Outlet />
      </main>
      <ReaderFooter />
    </div>
  )
}
