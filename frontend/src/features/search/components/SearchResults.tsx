import type { SearchResult } from '../model/searchResponse'
import type { SearchMore } from '../model/searchState'
import { SearchResultEntry } from './SearchResultEntry'

interface SearchResultsProps {
  items: SearchResult[]
  hasMore: boolean
  more: SearchMore
  onLoadMore: () => void
}

/** The results list, then either "Xem thêm" or the end line. There is no total. */
export function SearchResults({ items, hasMore, more, onLoadMore }: SearchResultsProps) {
  return (
    <>
      <ol className="result-list" aria-label="Kết quả tìm kiếm">
        {items.map((item, index) => (
          // The same item may come again on a later page when the content changes in between.
          <SearchResultEntry key={`${item.id}:${index}`} item={item} />
        ))}
      </ol>
      {more === 'failed' && (
        <p className="search-error results-error" role="alert">
          Không tải thêm được kết quả. Danh sách phía trên vẫn còn nguyên.
        </p>
      )}
      {hasMore ? (
        <div className="results-more">
          <button type="button" className="reset" disabled={more === 'loading'} onClick={onLoadMore}>
            {more === 'loading' ? 'Đang tải…' : more === 'failed' ? 'Thử lại' : 'Xem thêm'}
          </button>
        </div>
      ) : (
        <div className="results-end">
          <span>Đã hiển thị tất cả kết quả phù hợp.</span>
          <a href="#search-input">
            Tìm với từ khóa khác <span aria-hidden="true">↑</span>
          </a>
        </div>
      )}
    </>
  )
}
