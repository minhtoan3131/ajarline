import { useSearchParams } from 'react-router'

import { SearchForm } from '../features/search/components/SearchForm'
import { SearchResults } from '../features/search/components/SearchResults'
import { SearchStateMessage } from '../features/search/components/SearchStateMessage'
import { parseSearchQuery, searchParamsOf, type SearchQuery } from '../features/search/model/searchQuery'
import { useSearch } from '../features/search/useSearch'
import { ReaderPage } from '../shared/ui/ReaderPage'
import './SearchPage.css'

const SEARCH_LEAD =
  'Tìm trong bài viết, Module, Series và Tin công nghệ. Bắt đầu từ một từ khóa, một khái niệm kỹ thuật hoặc vấn đề bạn đang gặp.'

/**
 * Search page: the search setup, then the results on a brighter field. The
 * answer has no total and no sort, so the page shows neither. Class names
 * follow the reference page; the styles are in SearchPage.css.
 */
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
    <ReaderPage width="full">
      <title>{query.q === '' ? 'Tìm kiếm · Ajarline' : `${query.q} · Tìm kiếm · Ajarline`}</title>
      <div className="reader-search-page">
        <section aria-labelledby="search-title" className="search-intro">
          <div className="search-width">
            <span className="eyebrow">Tìm kiếm / Ajarline</span>
            <h1 id="search-title">Bạn đang muốn tìm hiểu điều gì?</h1>
            <p>{SEARCH_LEAD}</p>
            <SearchForm query={query} failure={failure} onSearch={search} />
          </div>
        </section>
        {showResults && (
          <section aria-labelledby="search-results-title" className="results">
            <div className="search-width">
              <div className="results-bar">
                <div>
                  <div className="results-kicker">Nội dung phù hợp</div>
                  <h2 className="results-title" id="search-results-title">
                    Kết quả cho “{query.q}”
                  </h2>
                </div>
              </div>
              <SearchStateMessage
                state={state}
                onRetry={retry}
                onClearFilter={() => search({ q: query.q, typesParam: null })}
                onReset={() => search({ q: '', typesParam: null })}
              />
              {state.status === 'loaded' && state.view.kind === 'results' && (
                <SearchResults items={state.items} hasMore={state.hasMore} more={state.more} onLoadMore={loadMore} />
              )}
            </div>
          </section>
        )}
      </div>
    </ReaderPage>
  )
}
