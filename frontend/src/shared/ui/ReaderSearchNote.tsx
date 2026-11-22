import { Link } from 'react-router'

/**
 * Small line at the end of a hub. Hubs have no filter of their own, so this
 * line sends the reader to Search instead.
 */
export function ReaderSearchNote({ lead }: { lead: string }) {
  return (
    <p className="reader-hub-note">
      {lead} <Link to="/search">Tìm trong toàn bộ nội dung</Link>.
    </p>
  )
}
