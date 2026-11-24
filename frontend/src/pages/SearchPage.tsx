import { Link, useSearchParams } from 'react-router'

import { SearchForm } from '../features/search/components/SearchForm'
import { SearchResults } from '../features/search/components/SearchResults'
import { SearchStateMessage } from '../features/search/components/SearchStateMessage'
import {
  parseSearchQuery,
  searchParamsOf,
  selectedTypesOf,
  typeLabelOf,
  type SearchQuery,
} from '../features/search/model/searchQuery'
import { useSearch } from '../features/search/useSearch'
import { standaloneIndexPath } from '../features/article-browsing/articleRoutes'
import { seriesIndexPath } from '../features/learning-navigation/learningRoutes'
import { newsIndexPath } from '../features/news-reading/newsRoutes'
import { TopicTags } from '../features/topic-browsing/components/TopicTags'
import { useTopicIndex } from '../features/topic-browsing/useTopicIndex'
import { ReaderPage } from '../shared/ui/ReaderPage'
import './SearchPage.css'

const SEARCH_LEAD = 'Một ô cho cả bài viết, Module, Series và tin công nghệ. Gõ điều bạn đang muốn hiểu, theo cách bạn vẫn nói.'

/**
 * Search page. Before a search it is an open desk: a large box, the type
 * filter, and ways to browse for a reader who does not know the word yet.
 * After a search the head shrinks so the results start high, and the box
 * stays above them to refine the query. The answer has no total and no
 * sort, so the page shows neither. The styles are in SearchPage.css.
 */
export function SearchPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const query = parseSearchQuery(searchParams)
  const { state, retry, loadMore } = useSearch(query)

  // A new search is a new history entry, so Back returns to the previous one.
  function search(next: SearchQuery) {
    setSearchParams(searchParamsOf(next))
  }

  // Back to the first state: no query, no filter, no results, the box ready to type in.
  function startOver() {
    search({ q: '', typesParam: null })
    document.getElementById('search-input')?.focus()
  }

  const searching = query.q !== ''
  const failure = state.status === 'failed' ? state.failure : null
  // A wrong query or type is shown at its field, so the results area stays out of the way.
  const showResults = searching && failure !== 'query' && failure !== 'types'

  return (
    <ReaderPage width="full">
      <title>{searching ? `${query.q} · Tìm kiếm · Ajarline` : 'Tìm kiếm · Ajarline'}</title>
      <div className={`reader-search-page${searching ? ' is-searching' : ''}`}>
        <section aria-labelledby="search-title" className="search-head">
          <div className="shell search-width">
            <div>
              <h1 id="search-title">{searching ? 'Tìm kiếm' : 'Tìm trong Ajarline'}</h1>
              {!searching && <p className="search-lead">{SEARCH_LEAD}</p>}
              <SearchForm query={query} failure={failure} onSearch={search} />
            </div>
          </div>
        </section>
        {showResults && (
          <section aria-labelledby="search-results-title" className="results">
            <div className="shell search-width">
              <div className="results-head">
                <div>
                  <h2 className="results-title" id="search-results-title">
                    Kết quả cho “{query.q}”
                  </h2>
                  <FilterSummary typesParam={query.typesParam} />
                </div>
                <button type="button" className="secondary-button start-over" onClick={startOver}>
                  Tìm với từ khóa khác
                </button>
              </div>
              <SearchStateMessage
                state={state}
                onRetry={retry}
                onClearFilter={() => search({ q: query.q, typesParam: null })}
                onReset={startOver}
              />
              {state.status === 'loaded' && state.view.kind === 'results' && (
                <SearchResults items={state.items} hasMore={state.hasMore} more={state.more} onLoadMore={loadMore} />
              )}
            </div>
          </section>
        )}
        {!searching && <BrowseInstead />}
      </div>
    </ReaderPage>
  )
}

/** Which types the shown results are limited to. Nothing shows without a filter. */
function FilterSummary({ typesParam }: { typesParam: string | null }) {
  const types = selectedTypesOf(typesParam)
  if (types.length === 0) {
    return <p className="results-scope">Trong mọi nội dung công khai</p>
  }
  return <p className="results-scope">Chỉ trong: {types.map(typeLabelOf).join(', ')}</p>
}

/**
 * For a reader who does not have the word yet: the public Topics, which lead
 * to their Topic Home and never become a query, and the two browse pages.
 * The Topics show only when they load; the browse links always do.
 */
function BrowseInstead() {
  const { state } = useTopicIndex()
  const topics = state.status === 'ready' ? state.topics : []

  return (
    <section aria-labelledby="browse-title" className="browse">
      <div className="shell search-width">
        <h2 id="browse-title" className="browse-title">
          Chưa biết gõ gì?
        </h2>
        <p className="browse-lead">Bắt đầu từ một chủ đề, hoặc xem nội dung theo loại.</p>
        <div className="browse-grid">
          {topics.length > 0 && (
            <div className="browse-block">
              <h3>Chủ đề</h3>
              <TopicTags topics={topics} label="Các chủ đề công khai" />
            </div>
          )}
          <div className="browse-block">
            <h3>Theo loại</h3>
            <ul className="browse-links">
              <li>
                <Link to={seriesIndexPath()}>Các Series học theo lộ trình</Link>
              </li>
              <li>
                <Link to={standaloneIndexPath()}>Bài viết độc lập</Link>
              </li>
              <li>
                <Link to={newsIndexPath()}>Tin công nghệ mới đăng</Link>
              </li>
              <li>
                <Link to="/topics">Tất cả chủ đề</Link>
              </li>
            </ul>
          </div>
        </div>
      </div>
    </section>
  )
}
