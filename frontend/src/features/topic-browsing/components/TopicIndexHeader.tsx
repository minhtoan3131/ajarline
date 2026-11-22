import { ReaderPageHeader } from '../../../shared/ui/ReaderPageHeader'

const TOPIC_INDEX_LEAD =
  'Mỗi chủ đề gom những nội dung được gắn cùng một nhãn. Chủ đề không phải lộ trình học: mở một chủ đề để xem các nội dung liên quan.'

/** Top of the Topic Index. It needs no data, so it also shows while the page loads or fails. */
export function TopicIndexHeader() {
  return <ReaderPageHeader title="Chủ đề" titleId="topic-index-title" lead={TOPIC_INDEX_LEAD} />
}
