import { useParams } from 'react-router'

import { PublicNewsView } from '../features/news-reading/components/PublicNewsView'
import { usePublicNews } from '../features/news-reading/usePublicNews'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import { NotFoundPage } from './NotFoundPage'

export function NewsPage() {
  const { slug = '' } = useParams()
  const { state, retry } = usePublicNews(slug)

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="reading">
          <ReaderStateBlock kind="loading" text="Đang tải tin…" />
        </ReaderPage>
      )
    case 'not-found':
      return <NotFoundPage />
    case 'failed':
      return (
        <ReaderPage width="reading">
          <ReaderStateBlock kind="error" text="Không tải được tin do lỗi kết nối hoặc máy chủ." onRetry={retry} />
        </ReaderPage>
      )
    case 'found':
      return (
        <ReaderPage width="reading">
          <PublicNewsView news={state.news} />
        </ReaderPage>
      )
  }
}
