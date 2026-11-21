import type { SearchResult } from '../model/searchResponse'
import type { SearchMore } from '../model/searchState'
import { SearchResultEntry } from './SearchResultEntry'

interface SearchResultsProps {
  items: SearchResult[]
  hasMore: boolean
  more: SearchMore
  onLoadMore: () => void
}

export function SearchResults({ items, hasMore, more, onLoadMore }: SearchResultsProps) {
  return (
    <>
      <ol className="reader-search-list" aria-label="Kết quả tìm kiếm">
        {items.map((item, index) => (
          // The same item may come again on a later page when the content changes in between.
          <SearchResultEntry key={`${item.id}:${index}`} item={item} />
        ))}
      </ol>
      {more === 'failed' && (
        <p className="reader-search-error" role="alert">
          Không tải thêm được kết quả. Danh sách phía trên vẫn còn nguyên.
        </p>
      )}
      {hasMore && (
        <button type="button" className="reader-button reader-search-more" disabled={more === 'loading'} onClick={onLoadMore}>
          {more === 'loading' ? 'Đang tải…' : more === 'failed' ? 'Thử lại' : 'Xem thêm'}
        </button>
      )}
    </>
  )
}
