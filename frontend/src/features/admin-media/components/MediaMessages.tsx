import { Link } from 'react-router'

import { mediaDetailPath } from '../mediaRoutes'
import type { MediaFailure } from '../model/mediaFailure'
import { mediaNoticeText, type MediaNotice } from '../model/mediaNotice'

/** Success notice of the library. A duplicate upload links to the image that already exists. */
export function MediaNoticeBar({ notice }: { notice: MediaNotice }) {
  const warning = notice.kind === 'missing'

  return (
    <p className={`admin-notice ${warning ? 'admin-notice-warning' : 'admin-notice-success'}`} role="status">
      {mediaNoticeText(notice)}
      {notice.kind === 'duplicate' && (
        <>
          {' '}
          <Link to={mediaDetailPath(notice.id)}>Mở ảnh</Link>
        </>
      )}
    </p>
  )
}

/** Failure message of the last action, or nothing when there is no failure. */
export function MediaFailureMessage({ failure }: { failure: MediaFailure | null }) {
  if (failure === null) {
    return null
  }
  return (
    <div className="admin-notice admin-notice-error" role="alert">
      {failure.kind === 'svg' ? (
        <>
          <p>SVG có phần tử hoặc thuộc tính không được phép. Hãy bỏ chúng khỏi file rồi tải lại:</p>
          <ul className="media-violations">
            {failure.violations.map((name, index) => (
              <li key={`${name}-${index}`}>
                <code>{name}</code>
              </li>
            ))}
          </ul>
        </>
      ) : (
        <p>{failureText(failure)}</p>
      )}
    </div>
  )
}

function failureText(failure: Exclude<MediaFailure, { kind: 'svg' }>): string {
  switch (failure.kind) {
    case 'fields':
      return 'Có ô cần sửa; xem thông báo dưới ô đó.'
    case 'file':
    case 'general':
      return failure.message
    case 'not-found':
      return 'Ảnh này không còn tồn tại.'
    case 'in-use':
      return 'Ảnh đang được dùng nên chưa xóa được. Xem danh sách chỗ dùng bên dưới.'
    case 'session-expired':
      return 'Phiên đăng nhập đã hết nên thao tác chưa được thực hiện.'
    case 'session-renewed':
      return 'Phiên làm việc vừa được làm mới. Hãy thực hiện lại thao tác.'
  }
}
