import { ReaderPageHeader } from '../../../shared/ui/ReaderPageHeader'

const SERIES_INDEX_LEAD = 'Lộ trình học theo thứ tự. Mỗi Series gồm các Module, mỗi Module gồm các bài viết.'

/** Top of the Series Index. It needs no data, so it also shows while the page loads or fails. */
export function SeriesIndexHeader() {
  return <ReaderPageHeader title="Series" titleId="series-index-title" lead={SERIES_INDEX_LEAD} />
}
