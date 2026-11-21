import { Link } from 'react-router'

import { seriesIndexPath } from '../../learning-navigation/learningRoutes'
import { newsIndexPath } from '../../news-reading/newsRoutes'
import type { SearchState, SearchView } from '../model/searchState'

interface SearchStateMessageProps {
  state: SearchState
  onRetry: () => void
  onClearFilter: () => void
}

/** The message of a search that shows no list. A search with results shows nothing here. */
export function SearchStateMessage({ state, onRetry, onClearFilter }: SearchStateMessageProps) {
  switch (state.status) {
    case 'initial':
      return null
    case 'loading':
      return (
        <p className="reader-state" role="status">
          Đang tìm…
        </p>
      )
    case 'failed':
      // A wrong query or type is reported at its own field.
      return state.failure === 'general' ? (
        <section className="reader-search-state" role="alert">
          <h3>Search hiện không thể hoàn thành.</h3>
          <p>Có thể do lỗi kết nối hoặc máy chủ. Từ khóa và bộ lọc vẫn được giữ nguyên.</p>
          <button type="button" className="reader-button" onClick={onRetry}>
            Thử lại
          </button>
        </section>
      ) : null
    case 'loaded':
      return <LoadedMessage view={state.view} onRetry={onRetry} onClearFilter={onClearFilter} />
  }
}

function LoadedMessage({
  view,
  onRetry,
  onClearFilter,
}: {
  view: SearchView
  onRetry: () => void
  onClearFilter: () => void
}) {
  switch (view.kind) {
    case 'results':
      return null
    case 'noResult':
      return (
        <section className="reader-search-state" role="status">
          <h3>Chưa tìm thấy kết quả phù hợp.</h3>
          <p>
            {view.filtered
              ? 'Thử bỏ bớt bộ lọc loại nội dung, dùng từ khóa ngắn hơn hoặc diễn đạt theo cách khác.'
              : 'Thử dùng từ khóa ngắn hơn hoặc diễn đạt theo cách khác. Ajarline chỉ hiển thị nội dung công khai.'}
          </p>
          <p>
            {view.filtered && (
              <button type="button" className="reader-button" onClick={onClearFilter}>
                Bỏ bộ lọc
              </button>
            )}{' '}
            <Link to={seriesIndexPath()}>Khám phá Series</Link> · <Link to={newsIndexPath()}>Xem Tin công nghệ</Link>
          </p>
        </section>
      )
    case 'pastEnd':
      return (
        <section className="reader-search-state" role="status">
          <h3>Không còn kết quả ở trang này.</h3>
          <p>Nội dung có thể đã thay đổi trong lúc bạn xem. Hãy tìm lại từ đầu.</p>
          <button type="button" className="reader-button" onClick={onRetry}>
            Tìm lại
          </button>
        </section>
      )
  }
}
