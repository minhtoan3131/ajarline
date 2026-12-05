import { useEffect, useRef } from 'react'
import { Link, useLocation, useSearchParams } from 'react-router'

import { SearchBrowseWays } from '../features/search/components/SearchBrowseWays'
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
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { useTopicIndex } from '../features/topic-browsing/useTopicIndex'
import { illustrations } from '../shared/assets/illustrations'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { TopicPicture } from '../shared/ui/TopicPicture'
import './SearchPage.css'

const SEARCH_LEAD = 'Bài viết, Module, Series và tin công nghệ. Gõ điều bạn đang muốn hiểu, theo cách bạn vẫn nói.'

/**
 * Search page. Before a search it is a night room with the card cabinet: a
 * large box, the type filter, and below it ways to browse for a reader who does
 * not know the word yet. After a search the page scrolls to the results, which
 * take the place of the browse block; the box and the filter follow as a compact
 * bar, and scrolling back up shows the whole room again. The answer has no total and no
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
    window.scrollTo({ top: 0 })
    document.getElementById('search-input')?.focus({ preventScroll: true })
  }

  const searching = query.q !== ''
  const failure = state.status === 'failed' ? state.failure : null
  // A wrong query or type is shown at its field, so the results area stays out of the way.
  const showResults = searching && failure !== 'query' && failure !== 'types'
  const resultsRef = useRef<HTMLElement>(null)
  const { key: visit } = useLocation()

  // Every search that is sent, and every arrival with words, brings the results
  // up: the head scrolls away and only the compact bar stays above them.
  useEffect(() => {
    if (searching) {
      resultsRef.current?.scrollIntoView?.({ behavior: scrollBehavior(), block: 'start' })
    }
  }, [visit, searching])

  // A wrong query or type is said at its field, which is in the head.
  const fieldFailed = failure === 'query' || failure === 'types'
  useEffect(() => {
    if (fieldFailed) {
      window.scrollTo({ top: 0, behavior: scrollBehavior() })
    }
  }, [fieldFailed])

  return (
    <ReaderPage width="full">
      <title>{searching ? `${query.q} · Tìm kiếm · Ajarline` : 'Tìm kiếm · Ajarline'}</title>
      <div className="reader-learning reader-search-page">
        <section aria-labelledby="search-title" className="search-head">
          <div className="shell">
            <div className="search-copy">
              <p className="kicker">Một ô cho mọi nội dung công khai</p>
              <h1 id="search-title">Tìm trong Ajarline</h1>
              <p className="lead">{SEARCH_LEAD}</p>
              <SearchForm query={query} failure={failure} onSearch={search} />
            </div>
          </div>
          <div aria-hidden="true" className="search-scene">
            <img alt="" decoding="async" height="320" src={illustrations.searchHead} width="960" />
          </div>
        </section>
        {showResults && (
          <section aria-labelledby="search-results-title" className="results" ref={resultsRef}>
            <div className="shell results-grid">
              <div className="results-main">
                <div className="results-head">
                  <div>
                    <h2 className="results-title" id="search-results-title">
                      Kết quả cho “{query.q}”
                    </h2>
                    <FilterSummary
                      typesParam={query.typesParam}
                      onClear={() => search({ q: query.q, typesParam: null })}
                    />
                  </div>
                  <button type="button" className="button-line" onClick={startOver}>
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
                  <SearchResults
                    items={state.items}
                    query={query.q}
                    hasMore={state.hasMore}
                    more={state.more}
                    onLoadMore={loadMore}
                  />
                )}
              </div>
              <SearchAside />
            </div>
          </section>
        )}
        {!searching && <BrowseInstead />}
      </div>
    </ReaderPage>
  )
}

/** Smooth, unless the reader asked for less motion. */
function scrollBehavior(): ScrollBehavior {
  const still = typeof window.matchMedia === 'function' && window.matchMedia('(prefers-reduced-motion: reduce)').matches
  return still ? 'auto' : 'smooth'
}

/** Which types the shown results are limited to, with a way to look in all of them. */
function FilterSummary({ typesParam, onClear }: { typesParam: string | null; onClear: () => void }) {
  const types = selectedTypesOf(typesParam)
  if (types.length === 0) {
    return <p className="results-scope">Trong mọi nội dung công khai</p>
  }
  return (
    <div className="results-scope">
      <p>Chỉ trong: {types.map(typeLabelOf).join(', ')}</p>
      <button type="button" onClick={onClear}>
        Tìm trong tất cả
      </button>
    </div>
  )
}

/** Beside the results: how to ask again, and ways to browse. */
function SearchAside() {
  return (
    <aside aria-label="Gợi ý khi tìm" className="search-aside">
      <div className="search-tips">
        <h2>Chưa thấy điều cần tìm?</h2>
        <ul>
          <li>Gõ cả câu hỏi, như khi hỏi một người bạn.</li>
          <li>Thử cách gọi khác của cùng một điều: tiếng Anh, tên thường gọi, từ ngắn hơn.</li>
          <li>Bớt bộ lọc loại nội dung để thấy rộng hơn.</li>
        </ul>
      </div>
      <div>
        <h2>Hoặc duyệt</h2>
        <SearchBrowseWays />
      </div>
    </aside>
  )
}

/**
 * For a reader who does not have the word yet: the public Topics, which lead
 * to their Topic Home and never become a query, and the browse pages.
 * The Topics show only when they load; the browse links always do.
 */
function BrowseInstead() {
  const { state } = useTopicIndex()
  const topics = state.status === 'ready' ? state.topics : []

  return (
    <section aria-labelledby="browse-title" className="browse">
      <div className="shell browse-grid">
        <div className="browse-intro">
          <h2 id="browse-title">Chưa biết gõ gì?</h2>
          <p>Bắt đầu từ một chủ đề, hoặc xem nội dung theo loại.</p>
          <img alt="" decoding="async" height="240" src={illustrations.searchIdle} width="360" />
        </div>
        <div className="browse-main">
          {topics.length > 0 && (
            <div>
              <h3>Chủ đề</h3>
              <ul aria-label="Các chủ đề công khai" className="browse-topics">
                {topics.map((topic) => (
                  <li key={topic.id}>
                    <Link to={topicHomePath(topic.slug)}>
                      <TopicPicture height={48} sizes="64px" topic={topic} width={64} />
                      {topic.name}
                    </Link>
                  </li>
                ))}
              </ul>
            </div>
          )}
          <div>
            <h3>Theo loại</h3>
            <SearchBrowseWays />
          </div>
        </div>
      </div>
    </section>
  )
}
