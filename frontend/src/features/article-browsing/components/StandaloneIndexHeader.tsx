import { ReaderPageHeader } from '../../../shared/ui/ReaderPageHeader'

const STANDALONE_INDEX_LEAD = 'Những bài đọc riêng lẻ. Mỗi bài đứng một mình, không theo trình tự nào.'

/** Top of the standalone Article Index. It needs no data, so it also shows while the page loads or fails. */
export function StandaloneIndexHeader() {
  return <ReaderPageHeader title="Bài viết độc lập" titleId="standalone-index-title" lead={STANDALONE_INDEX_LEAD} />
}
