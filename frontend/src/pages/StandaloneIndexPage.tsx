import { Link, Navigate, useSearchParams } from 'react-router'

import { isStandaloneIndexQuery, standaloneIndexPath } from '../features/article-browsing/articleRoutes'
import { StandaloneIndexHeader } from '../features/article-browsing/components/StandaloneIndexHeader'
import { StandaloneIndexSide } from '../features/article-browsing/components/StandaloneIndexSide'
import { StandaloneIndexView } from '../features/article-browsing/components/StandaloneIndexView'
import { groupByFirstLetter } from '../features/article-browsing/model/letterGroups'
import { useStandaloneIndex, type StandaloneIndexState } from '../features/article-browsing/useStandaloneIndex'
import { seriesIndexPath } from '../features/learning-navigation/learningRoutes'
import { pageFromQuery } from '../shared/lib/pageFromQuery'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import './StandaloneIndexPage.css'

const WAYS = [
  {
    title: 'Không thấy bài viết bạn cần?',
    text: 'Tìm trong mọi bài viết, Series và tin.',
    label: 'Mở Tìm kiếm',
    to: '/search',
  },
  {
    title: 'Muốn học có thứ tự?',
    text: 'Series nối nhiều bài thành một lộ trình.',
    label: 'Xem các Series',
    to: seriesIndexPath(),
  },
  {
    title: 'Đi theo một mảng?',
    text: 'Mỗi chủ đề gom Series, bài viết và tin cùng mảng.',
    label: 'Xem các chủ đề',
    to: '/topics',
  },
]

export function StandaloneIndexPage() {
  const [searchParams] = useSearchParams()

  // Replace, so Back does not return to a URL that redirects again.
  if (!isStandaloneIndexQuery(searchParams)) {
    return <Navigate to={standaloneIndexPath()} replace />
  }
  return <StandaloneIndexScreen page={pageFromQuery(searchParams.get('page'))} />
}

/** Loads the page only for a valid URL, so a bad link never costs a request. */
function StandaloneIndexScreen({ page }: { page: number }) {
  const { state, retry } = useStandaloneIndex(page)
  const collection = state.status === 'found' ? state.collection : null
  const groups = collection === null ? [] : groupByFirstLetter(collection.items)

  return (
    <ReaderPage width="full">
      <title>Bài viết độc lập · Ajarline</title>
      <div className="reader-learning reader-standalone">
        <StandaloneIndexHeader />
        <section aria-labelledby="standalone-list-title" className="article-catalog">
          <div className="shell article-grid">
            <div className="article-main">
              <div className="article-catalog-head">
                <h2 id="standalone-list-title">Các bài hiện có</h2>
                <p>Xếp theo tên, A–Z</p>
              </div>
              <ListBody groups={groups} state={state} onRetry={retry} />
            </div>
            <StandaloneIndexSide
              groups={groups}
              wholeList={collection !== null && collection.page === 0 && !collection.hasMore}
            />
          </div>
        </section>
        <aside aria-label="Lối đi khác" className="article-ways">
          <ul className="shell">
            {WAYS.map((way) => (
              <li key={way.to}>
                <h2>{way.title}</h2>
                <p>{way.text}</p>
                <Link className="reader-more" to={way.to}>
                  {way.label}
                </Link>
              </li>
            ))}
          </ul>
        </aside>
      </div>
    </ReaderPage>
  )
}

function ListBody({
  state,
  groups,
  onRetry,
}: {
  state: StandaloneIndexState
  groups: ReturnType<typeof groupByFirstLetter>
  onRetry: () => void
}) {
  switch (state.status) {
    case 'loading':
      return (
        <>
          <ReaderStateBlock kind="loading" text="Đang tải danh sách bài viết…" />
          <div aria-hidden="true" className="article-wait">
            <span />
            <span />
            <span />
          </div>
        </>
      )
    case 'failed':
      return (
        <ReaderStateBlock
          kind="error"
          text="Không tải được danh sách bài viết do lỗi kết nối hoặc máy chủ."
          onRetry={onRetry}
        />
      )
    case 'found':
      return <StandaloneIndexView collection={state.collection} groups={groups} />
  }
}
