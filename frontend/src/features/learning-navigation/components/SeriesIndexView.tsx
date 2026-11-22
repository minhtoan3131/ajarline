import { Link } from 'react-router'

import { Pagination } from '../../../shared/ui/Pagination'
import { ReaderStateBlock } from '../../../shared/ui/ReaderStateBlock'
import { SERIES_PAGE_SIZE } from '../api/publicLearningApi'
import { seriesIndexPath } from '../learningRoutes'
import type { SeriesCollectionPage } from '../model/seriesCollection'
import { SeriesIndexEntry } from './SeriesIndexEntry'

/**
 * Series Index body: the public Series as a catalog, one page at a time. The
 * header is drawn by the page, so it keeps the same place while the list loads.
 */
export function SeriesIndexView({ collection }: { collection: SeriesCollectionPage }) {
  return (
    <>
      <title>Series · Ajarline</title>
      <IndexBody collection={collection} />
      <p className="reader-catalog-note">
        Không thấy Series bạn cần? <Link to="/search">Tìm trong toàn bộ nội dung</Link>.
      </p>
    </>
  )
}

function IndexBody({ collection }: { collection: SeriesCollectionPage }) {
  if (collection.items.length === 0) {
    return collection.page === 0 ? (
      <ReaderStateBlock kind="empty" text="Chưa có Series nào được công khai." />
    ) : (
      <ReaderStateBlock kind="empty" text="Trang này không còn nội dung.">
        <Link to={seriesIndexPath()}>Về trang đầu</Link>
      </ReaderStateBlock>
    )
  }
  return (
    <>
      <ul className="reader-catalog-list" aria-label="Các Series">
        {collection.items.map((series, index) => (
          <SeriesIndexEntry
            key={series.id}
            series={series}
            ordinal={collection.page * SERIES_PAGE_SIZE + index + 1}
          />
        ))}
      </ul>
      <Pagination page={collection.page} hasMore={collection.hasMore} pathOf={seriesIndexPath} />
    </>
  )
}
