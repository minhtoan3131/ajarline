import { Link } from 'react-router'

import { illustrations } from '../../../shared/assets/illustrations'
import { seriesIndexPath } from '../../learning-navigation/learningRoutes'
import { newsIndexPath } from '../../news-reading/newsRoutes'
import type { SearchState, SearchView } from '../model/searchState'

interface SearchStateMessageProps {
  state: SearchState
  onRetry: () => void
  onClearFilter: () => void
  onReset: () => void
}

/** The message of a search that shows no list. A search with results shows nothing here. */
export function SearchStateMessage({ state, onRetry, onClearFilter, onReset }: SearchStateMessageProps) {
  switch (state.status) {
    case 'initial':
      return null
    case 'loading':
      return (
        <div className="results-loading" role="status">
          <p>Đang tìm…</p>
          <span aria-hidden="true" />
          <span aria-hidden="true" />
          <span aria-hidden="true" />
        </div>
      )
    case 'failed':
      // A wrong query or type is reported at its own field.
      return state.failure === 'general' ? (
        <div className="empty" role="alert">
          <StateArt src={illustrations.stateError} />
          <h3>Search hiện không thể hoàn thành.</h3>
          <p>Có thể do lỗi kết nối hoặc máy chủ. Từ khóa và bộ lọc vẫn được giữ nguyên.</p>
          <div className="empty-actions">
            <button type="button" className="button-line" onClick={onRetry}>
              Thử lại
            </button>
          </div>
        </div>
      ) : null
    case 'loaded':
      return <LoadedMessage view={state.view} onRetry={onRetry} onClearFilter={onClearFilter} onReset={onReset} />
  }
}

function LoadedMessage({
  view,
  onRetry,
  onClearFilter,
  onReset,
}: {
  view: SearchView
  onRetry: () => void
  onClearFilter: () => void
  onReset: () => void
}) {
  switch (view.kind) {
    case 'results':
      return null
    case 'noResult':
      return (
        <div className="empty" role="status">
          <StateArt src={illustrations.stateNoResult} />
          <h3>Chưa tìm thấy kết quả phù hợp.</h3>
          <p>
            {view.filtered
              ? 'Thử bỏ bớt bộ lọc loại nội dung, dùng từ khóa ngắn hơn hoặc diễn đạt theo cách khác.'
              : 'Thử dùng từ khóa ngắn hơn hoặc diễn đạt theo cách khác. Ajarline chỉ hiển thị nội dung công khai.'}
          </p>
          <div className="empty-actions">
            {view.filtered ? (
              <button type="button" className="button-line" onClick={onClearFilter}>
                Bỏ bộ lọc
              </button>
            ) : (
              <button type="button" className="button-line" onClick={onReset}>
                Đặt lại tìm kiếm
              </button>
            )}
            <Link to="/topics">Duyệt theo chủ đề</Link>
            <Link to={seriesIndexPath()}>Xem các Series</Link>
            <Link to={newsIndexPath()}>Xem tin công nghệ</Link>
          </div>
        </div>
      )
    case 'pastEnd':
      return (
        <div className="empty" role="status">
          <StateArt src={illustrations.stateEmpty} />
          <h3>Không còn kết quả ở trang này.</h3>
          <p>Nội dung có thể đã thay đổi trong lúc bạn xem. Hãy tìm lại từ đầu.</p>
          <div className="empty-actions">
            <button type="button" className="button-line" onClick={onRetry}>
              Tìm lại
            </button>
          </div>
        </div>
      )
  }
}

/** The scene of a state. It is decoration: the words carry the state. */
function StateArt({ src }: { src: string }) {
  return <img alt="" className="empty-art" decoding="async" height="240" src={src} width="360" />
}
