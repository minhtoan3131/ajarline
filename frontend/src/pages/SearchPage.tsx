import { useSearchParams } from 'react-router'

import { SearchForm } from '../features/search/components/SearchForm'
import { SearchResults } from '../features/search/components/SearchResults'
import { SearchStateMessage } from '../features/search/components/SearchStateMessage'
import { parseSearchQuery, searchParamsOf, type SearchQuery } from '../features/search/model/searchQuery'
import { useSearch } from '../features/search/useSearch'
import { ReaderPage } from '../shared/ui/ReaderPage'

export function SearchPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const query = parseSearchQuery(searchParams)
  const { state, retry, loadMore } = useSearch(query)

  // A new search is a new history entry, so Back returns to the previous one.
  function search(next: SearchQuery) {
    setSearchParams(searchParamsOf(next))
  }

  const failure = state.status === 'failed' ? state.failure : null
  // A wrong query or type is shown at its field, so the results area stays out of the way.
  const showResults = query.q !== '' && failure !== 'query' && failure !== 'types'

  return (
    <ReaderPage width="hub">
    <section className="reader-search" aria-labelledby="search-title">
      <title>{query.q === '' ? 'Tìm kiếm · Ajarline' : `${query.q} · Tìm kiếm · Ajarline`}</title>
      <header className="reader-search-intro">
        <span className="reader-eyebrow">Tìm kiếm / Ajarline</span>
        <h1 id="search-title">Bạn đang muốn tìm hiểu điều gì?</h1>
        <p>
          Tìm trong bài viết, Module, Series và Tin chọn lọc. Bắt đầu từ một từ khóa, một khái niệm kỹ thuật hoặc
          vấn đề bạn đang gặp.
        </p>
        <SearchForm query={query} failure={failure} onSearch={search} />
      </header>
      {showResults && (
        <section className="reader-search-results" aria-labelledby="search-results-title">
          <p className="reader-search-kicker">Nội dung phù hợp</p>
          <h2 id="search-results-title">Kết quả cho “{query.q}”</h2>
          <SearchStateMessage
            state={state}
            onRetry={retry}
            onClearFilter={() => search({ q: query.q, typesParam: null })}
          />
          {state.status === 'loaded' && state.view.kind === 'results' && (
            <SearchResults items={state.items} hasMore={state.hasMore} more={state.more} onLoadMore={loadMore} />
          )}
        </section>
      )}
    </section>
    </ReaderPage>
  )
}
