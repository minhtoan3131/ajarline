import { Link } from 'react-router'

import { Pagination } from '../../../shared/ui/Pagination'
import { ReaderSearchNote } from '../../../shared/ui/ReaderSearchNote'
import { ReaderStateBlock } from '../../../shared/ui/ReaderStateBlock'
import type { NewsCollectionPage } from '../model/newsCollection'
import { newsIndexPath } from '../newsRoutes'
import { NewsIndexEntry } from './NewsIndexEntry'

const SEARCH_NOTE_LEAD = 'Không thấy tin bạn cần?'

/**
 * News Index body: the public News, one page at a time. The header is drawn by
 * the page, so it keeps the same place while the list loads.
 */
export function NewsIndexView({ collection }: { collection: NewsCollectionPage }) {
  return (
    <>
      <title>Tin công nghệ · Ajarline</title>
      <IndexBody collection={collection} />
      <ReaderSearchNote lead={SEARCH_NOTE_LEAD} />
    </>
  )
}

function IndexBody({ collection }: { collection: NewsCollectionPage }) {
  if (collection.items.length === 0) {
    return collection.page === 0 ? (
      <ReaderStateBlock kind="empty" text="Chưa có tin nào được công khai." />
    ) : (
      <ReaderStateBlock kind="empty" text="Trang này không còn nội dung.">
        <Link to={newsIndexPath()}>Về trang đầu</Link>
      </ReaderStateBlock>
    )
  }
  return (
    <>
      <ul className="reader-news-grid" aria-label="Các tin">
        {collection.items.map((news) => (
          <NewsIndexEntry key={news.id} news={news} />
        ))}
      </ul>
      <Pagination page={collection.page} hasMore={collection.hasMore} pathOf={newsIndexPath} />
    </>
  )
}
