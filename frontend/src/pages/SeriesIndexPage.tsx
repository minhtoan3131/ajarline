import { useSearchParams } from 'react-router'

import { SeriesIndexHeader } from '../features/learning-navigation/components/SeriesIndexHeader'
import { SeriesIndexView } from '../features/learning-navigation/components/SeriesIndexView'
import { useSeriesIndex } from '../features/learning-navigation/useSeriesIndex'
import { pageFromQuery } from '../shared/lib/pageFromQuery'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'

export function SeriesIndexPage() {
  const [searchParams] = useSearchParams()
  const { state, retry } = useSeriesIndex(pageFromQuery(searchParams.get('page')))

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="hub">
          <SeriesIndexHeader />
          <ReaderStateBlock kind="loading" text="Đang tải danh sách Series…" />
        </ReaderPage>
      )
    case 'failed':
      return (
        <ReaderPage width="hub">
          <SeriesIndexHeader />
          <ReaderStateBlock
            kind="error"
            text="Không tải được danh sách Series do lỗi kết nối hoặc máy chủ."
            onRetry={retry}
          />
        </ReaderPage>
      )
    case 'found':
      return (
        <ReaderPage width="hub">
          <SeriesIndexHeader />
          <SeriesIndexView collection={state.collection} />
        </ReaderPage>
      )
  }
}
