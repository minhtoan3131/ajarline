import { useSearchParams } from 'react-router'

import { NewsIndexHeader } from '../features/news-reading/components/NewsIndexHeader'
import { NewsIndexView } from '../features/news-reading/components/NewsIndexView'
import { useNewsIndex } from '../features/news-reading/useNewsIndex'
import { pageFromQuery } from '../shared/lib/pageFromQuery'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'

export function NewsIndexPage() {
  const [searchParams] = useSearchParams()
  const { state, retry } = useNewsIndex(pageFromQuery(searchParams.get('page')))

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="hub">
          <NewsIndexHeader />
          <ReaderStateBlock kind="loading" text="Đang tải danh sách tin…" />
        </ReaderPage>
      )
    case 'failed':
      return (
        <ReaderPage width="hub">
          <NewsIndexHeader />
          <ReaderStateBlock kind="error" text="Không tải được danh sách tin do lỗi kết nối hoặc máy chủ." onRetry={retry} />
        </ReaderPage>
      )
    case 'found':
      return (
        <ReaderPage width="hub">
          <NewsIndexHeader />
          <NewsIndexView collection={state.collection} />
        </ReaderPage>
      )
  }
}
