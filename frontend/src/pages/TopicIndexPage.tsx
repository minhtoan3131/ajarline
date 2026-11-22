import { TopicIndexHeader } from '../features/topic-browsing/components/TopicIndexHeader'
import { TopicIndexView } from '../features/topic-browsing/components/TopicIndexView'
import { useTopicIndex } from '../features/topic-browsing/useTopicIndex'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'

export function TopicIndexPage() {
  const { state, retry } = useTopicIndex()

  switch (state.status) {
    case 'loading':
      return (
        <ReaderPage width="hub">
          <TopicIndexHeader />
          <ReaderStateBlock kind="loading" text="Đang tải danh sách chủ đề…" />
        </ReaderPage>
      )
    case 'failed':
      return (
        <ReaderPage width="hub">
          <TopicIndexHeader />
          <ReaderStateBlock
            kind="error"
            text="Không tải được danh sách chủ đề do lỗi kết nối hoặc máy chủ."
            onRetry={retry}
          />
        </ReaderPage>
      )
    case 'ready':
      return (
        <ReaderPage width="hub">
          <TopicIndexView topics={state.topics} />
        </ReaderPage>
      )
  }
}
