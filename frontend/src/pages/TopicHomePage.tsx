import { useParams, useSearchParams } from 'react-router'

import { TopicHomeView } from '../features/topic-browsing/components/TopicHomeView'
import { useTopicHome } from '../features/topic-browsing/useTopicHome'
import { pageFromQuery } from '../shared/lib/pageFromQuery'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import { NotFoundPage } from './NotFoundPage'

export function TopicHomePage() {
  const { slug = '' } = useParams()
  const [searchParams] = useSearchParams()
  const page = pageFromQuery(searchParams.get('page'))
  const { state, retry } = useTopicHome(slug, page)

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="reading">
          <ReaderStateBlock kind="loading" text="Đang tải chủ đề…" />
        </ReaderPage>
      )
    case 'not-found':
      return <NotFoundPage />
    case 'failed':
      return (
        <ReaderPage width="reading">
          <ReaderStateBlock kind="error" text="Không tải được chủ đề do lỗi kết nối hoặc máy chủ." onRetry={retry} />
        </ReaderPage>
      )
    case 'found':
      return (
        <ReaderPage width="reading">
          <TopicHomeView topic={state.topic} content={state.content} />
        </ReaderPage>
      )
  }
}
