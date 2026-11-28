import { Link } from 'react-router'

import { seriesIndexPath } from '../features/learning-navigation/learningRoutes'
import { illustrations } from '../shared/assets/illustrations'
import { ReaderPage } from '../shared/ui/ReaderPage'

/**
 * Public not-found state: a door that stays shut, the other corners still open.
 * Missing and non-public content share this one message, so a reader can never
 * tell a draft from a missing page.
 */
export function NotFoundPage() {
  return (
    <ReaderPage width="hub">
      <section className="reader-state reader-state-scene reader-state-404">
        <title>Không tìm thấy · Ajarline</title>
        <div className="reader-state-copy">
          <p className="reader-state-kicker">
            <i aria-hidden="true" />
            404
          </p>
          <h1>Không tìm thấy nội dung</h1>
          <p>Nội dung này không khả dụng hoặc không tồn tại.</p>
          <p className="reader-state-sub">
            Có thể đường dẫn bị gõ sai hoặc đã cũ. Cánh cửa này đóng, nhưng những góc khác của căn phòng vẫn mở.
          </p>
          <div className="reader-state-actions">
            <Link className="reader-button reader-button-night" to={seriesIndexPath()}>
              Xem các Series
              <span aria-hidden="true">→</span>
            </Link>
            <Link className="reader-text-link" to="/search">
              Tìm trong Ajarline
            </Link>
          </div>
        </div>
        <figure aria-hidden="true" className="reader-state-art">
          <img alt="" decoding="async" height="240" src={illustrations.state404} width="360" />
        </figure>
      </section>
    </ReaderPage>
  )
}
