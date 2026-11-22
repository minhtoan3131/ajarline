import { useParams } from 'react-router'

import { ModuleView } from '../features/learning-navigation/components/ModuleView'
import { usePublicModule } from '../features/learning-navigation/usePublicModule'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import { NotFoundPage } from './NotFoundPage'

export function ModulePage() {
  const { slug = '' } = useParams()
  const { state, retry } = usePublicModule(slug)

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="reading">
          <ReaderStateBlock kind="loading" text="Đang tải Module…" />
        </ReaderPage>
      )
    case 'not-found':
      return <NotFoundPage />
    case 'failed':
      return (
        <ReaderPage width="reading">
          <ReaderStateBlock kind="error" text="Không tải được Module do lỗi kết nối hoặc máy chủ." onRetry={retry} />
        </ReaderPage>
      )
    case 'found':
      return (
        <ReaderPage width="reading">
          <ModuleView module={state.module} />
        </ReaderPage>
      )
  }
}
