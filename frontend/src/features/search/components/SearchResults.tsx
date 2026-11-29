import type { SearchResult } from '../model/searchResponse'
import type { SearchMore } from '../model/searchState'
import { SearchResultEntry } from './SearchResultEntry'

interface SearchResultsProps {
  items: SearchResult[]
  /** The query of these results, whose words are marked in them. */
  query: string
  hasMore: boolean
  more: SearchMore
  onLoadMore: () => void
}

/** The results list, then either "Xem thêm" or the end line. There is no total. */
export function SearchResults({ items, query, hasMore, more, onLoadMore }: SearchResultsProps) {
  return (
    <>
      <ol className="result-list" aria-label="Kết quả tìm kiếm">
        {items.map((item, index) => (
          // The same item may come again on a later page when the content changes in between.
          <SearchResultEntry key={`${item.id}:${index}`} item={item} query={query} />
        ))}
      </ol>
      {more === 'failed' && (
        <p className="search-error results-error" role="alert">
          Không tải thêm được kết quả. Danh sách phía trên vẫn còn nguyên.
        </p>
      )}
      {hasMore ? (
        <div className="results-more">
          <button type="button" className="more-button" disabled={more === 'loading'} onClick={onLoadMore}>
            {more === 'loading' ? 'Đang tải…' : more === 'failed' ? 'Thử lại' : 'Xem thêm kết quả'}
          </button>
        </div>
      ) : (
        <p className="results-end">Đã hiển thị tất cả kết quả phù hợp.</p>
      )}
    </>
  )
}
