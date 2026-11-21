import type { SearchResult } from '../model/searchResponse'
import { SearchResultEntry } from './SearchResultEntry'

export function SearchResults({ items }: { items: SearchResult[] }) {
  return (
    <ol className="reader-search-list" aria-label="Kết quả tìm kiếm">
      {items.map((item, index) => (
        // The same item may come again on a later page when the content changes in between.
        <SearchResultEntry key={`${item.id}:${index}`} item={item} />
      ))}
    </ol>
  )
}
