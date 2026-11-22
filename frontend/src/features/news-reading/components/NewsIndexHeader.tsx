import { ReaderPageHeader } from '../../../shared/ui/ReaderPageHeader'

const NEWS_INDEX_LEAD = 'Tin công nghệ kèm nguồn gốc để bạn tự kiểm chứng.'

/** Top of the News Index. It needs no data, so it also shows while the page loads or fails. */
export function NewsIndexHeader() {
  return <ReaderPageHeader title="Tin công nghệ" titleId="news-index-title" lead={NEWS_INDEX_LEAD} />
}
