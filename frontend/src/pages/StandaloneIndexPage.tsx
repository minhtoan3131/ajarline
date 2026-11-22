import { Navigate, useSearchParams } from 'react-router'

import { isStandaloneIndexQuery, standaloneIndexPath } from '../features/article-browsing/articleRoutes'
import { StandaloneIndexHeader } from '../features/article-browsing/components/StandaloneIndexHeader'
import { StandaloneIndexView } from '../features/article-browsing/components/StandaloneIndexView'
import { useStandaloneIndex } from '../features/article-browsing/useStandaloneIndex'
import { pageFromQuery } from '../shared/lib/pageFromQuery'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'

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

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="hub">
          <StandaloneIndexHeader />
          <ReaderStateBlock kind="loading" text="Đang tải danh sách bài viết…" />
        </ReaderPage>
      )
    case 'failed':
      return (
        <ReaderPage width="hub">
          <StandaloneIndexHeader />
          <ReaderStateBlock
            kind="error"
            text="Không tải được danh sách bài viết do lỗi kết nối hoặc máy chủ."
            onRetry={retry}
          />
        </ReaderPage>
      )
    case 'found':
      return (
        <ReaderPage width="hub">
          <StandaloneIndexHeader />
          <StandaloneIndexView collection={state.collection} />
        </ReaderPage>
      )
  }
}
