import { useParams } from 'react-router'

import { SeriesView } from '../features/learning-navigation/components/SeriesView'
import { usePublicSeries } from '../features/learning-navigation/usePublicSeries'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import { NotFoundPage } from './NotFoundPage'

export function SeriesPage() {
  const { slug = '' } = useParams()
  const { state, retry } = usePublicSeries(slug)

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="reading">
          <ReaderStateBlock kind="loading" text="Đang tải Series…" />
        </ReaderPage>
      )
    case 'not-found':
      return <NotFoundPage />
    case 'failed':
      return (
        <ReaderPage width="reading">
          <ReaderStateBlock kind="error" text="Không tải được Series do lỗi kết nối hoặc máy chủ." onRetry={retry} />
        </ReaderPage>
      )
    case 'found':
      return (
        <ReaderPage width="reading">
          <SeriesView series={state.series} />
        </ReaderPage>
      )
  }
}
