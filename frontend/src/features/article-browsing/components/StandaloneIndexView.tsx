import { Link } from 'react-router'

import { Pagination } from '../../../shared/ui/Pagination'
import { ReaderStateBlock } from '../../../shared/ui/ReaderStateBlock'
import { standaloneIndexPath } from '../articleRoutes'
import type { ArticleCollectionPage } from '../model/articleCollection'
import type { LetterGroup } from '../model/letterGroups'
import { StandaloneArticleEntry } from './StandaloneArticleEntry'
import { letterGroupId } from './StandaloneIndexSide'

/**
 * The list of the standalone Article Index: one column to read down, with the
 * first letter shown only where it changes. No counts and no sequence: each
 * Article stands alone.
 */
export function StandaloneIndexView({
  collection,
  groups,
}: {
  collection: ArticleCollectionPage
  groups: LetterGroup[]
}) {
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
      <ul aria-label="Các bài viết độc lập" className="letter-list">
        {groups.map((group, index) => (
          <li className="letter-group" id={letterGroupId(index)} key={letterGroupId(index)}>
            <h3>{group.letter}</h3>
            <ul>
              {group.items.map((article) => (
                <StandaloneArticleEntry key={article.id} article={article} />
              ))}
            </ul>
          </li>
        ))}
      </ul>
      <div className="list-end">
        <Pagination page={collection.page} hasMore={collection.hasMore} pathOf={standaloneIndexPath} />
      </div>
    </>
  )
}
