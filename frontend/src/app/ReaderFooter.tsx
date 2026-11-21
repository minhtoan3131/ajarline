import { Link } from 'react-router'

/** Footer of every Reader page. It links only to pages that always exist. */
export function ReaderFooter() {
  return (
    <footer className="reader-footer">
      <div className="reader-shell reader-footer-bar">
        <Link to="/" className="reader-brand">
          <span className="reader-brand-mark" aria-hidden="true" />
          <span>Ajarline</span>
        </Link>
        <small>Một không gian độc lập để học và chia sẻ tri thức công nghệ.</small>
        <nav className="reader-footer-links" aria-label="Liên kết cuối trang">
          <Link to="/topics">Chủ đề</Link>
          <Link to="/about">Về Ajarline</Link>
        </nav>
      </div>
    </footer>
  )
}
