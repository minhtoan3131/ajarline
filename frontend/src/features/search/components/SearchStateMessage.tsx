import { Link } from 'react-router'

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
        <p className="results-loading" role="status">
          Đang tìm…
        </p>
      )
    case 'failed':
      // A wrong query or type is reported at its own field.
      return state.failure === 'general' ? (
        <div className="empty" role="alert">
          <h3>Search hiện không thể hoàn thành.</h3>
          <p>Có thể do lỗi kết nối hoặc máy chủ. Từ khóa và bộ lọc vẫn được giữ nguyên.</p>
          <div className="empty-actions">
            <button type="button" className="reset" onClick={onRetry}>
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
          <h3>Chưa tìm thấy kết quả phù hợp.</h3>
          <p>
            {view.filtered
              ? 'Thử bỏ bớt bộ lọc loại nội dung, dùng từ khóa ngắn hơn hoặc diễn đạt theo cách khác.'
              : 'Thử dùng từ khóa ngắn hơn hoặc diễn đạt theo cách khác. Ajarline chỉ hiển thị nội dung công khai.'}
          </p>
          <div className="empty-actions">
            {view.filtered ? (
              <button type="button" className="reset" onClick={onClearFilter}>
                Bỏ bộ lọc
              </button>
            ) : (
              <button type="button" className="reset" onClick={onReset}>
                Đặt lại tìm kiếm
              </button>
            )}
            <Link to={seriesIndexPath()}>
              Khám phá Series <span aria-hidden="true">↗</span>
            </Link>
            <Link to={newsIndexPath()}>
              Xem Tin công nghệ <span aria-hidden="true">↗</span>
            </Link>
          </div>
        </div>
      )
    case 'pastEnd':
      return (
        <div className="empty" role="status">
          <h3>Không còn kết quả ở trang này.</h3>
          <p>Nội dung có thể đã thay đổi trong lúc bạn xem. Hãy tìm lại từ đầu.</p>
          <div className="empty-actions">
            <button type="button" className="reset" onClick={onRetry}>
              Tìm lại
            </button>
          </div>
        </div>
      )
  }
}
