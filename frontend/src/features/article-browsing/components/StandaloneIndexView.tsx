import { Link } from 'react-router'

import { Pagination } from '../../../shared/ui/Pagination'
import { ReaderSearchNote } from '../../../shared/ui/ReaderSearchNote'
import { ReaderStateBlock } from '../../../shared/ui/ReaderStateBlock'
import { standaloneIndexPath } from '../articleRoutes'
import type { ArticleCollectionPage } from '../model/articleCollection'
import { StandaloneArticleEntry } from './StandaloneArticleEntry'

const SEARCH_NOTE_LEAD = 'Không thấy bài viết bạn cần?'

/**
 * Standalone Article Index body. It shows no counts and no sequence: each
 * Article stands alone. The header is drawn by the page, so it keeps the same
 * place while the list loads.
 */
export function StandaloneIndexView({ collection }: { collection: ArticleCollectionPage }) {
  return (
    <>
      <title>Bài viết độc lập · Ajarline</title>
      <IndexBody collection={collection} />
      <ReaderSearchNote lead={SEARCH_NOTE_LEAD} />
    </>
  )
}

function IndexBody({ collection }: { collection: ArticleCollectionPage }) {
  if (collection.items.length === 0) {
    return collection.page === 0 ? (
      <ReaderStateBlock kind="empty" text="Chưa có bài viết độc lập nào được công khai." />
    ) : (
      <ReaderStateBlock kind="empty" text="Trang này không còn nội dung.">
        <Link to={standaloneIndexPath()}>Về trang đầu</Link>
      </ReaderStateBlock>
    )
  }
  return (
    <>
      <ul className="reader-catalog-list" aria-label="Các bài viết độc lập">
        {collection.items.map((article) => (
          <StandaloneArticleEntry key={article.id} article={article} />
        ))}
      </ul>
      <Pagination page={collection.page} hasMore={collection.hasMore} pathOf={standaloneIndexPath} />
    </>
  )
}
