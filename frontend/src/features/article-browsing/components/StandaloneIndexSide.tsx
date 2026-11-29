import type { FormEvent } from 'react'
import { useNavigate } from 'react-router'

import type { LetterGroup } from '../model/letterGroups'

/** Id of a letter group in the list. */
export function letterGroupId(index: number): string {
  return `standalone-letter-${index}`
}

/**
 * Beside the list: a box that sends the words to Search, limited to Articles,
 * and the letters of this page. Search cannot limit to standalone Articles, so
 * the words only promise Articles.
 */
export function StandaloneIndexSide({ groups, wholeList }: { groups: LetterGroup[]; wholeList: boolean }) {
  const navigate = useNavigate()

  function search(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const q = String(new FormData(event.currentTarget).get('q') ?? '').trim()
    if (q !== '') {
      navigate(`/search?${new URLSearchParams({ q, types: 'article' }).toString()}`)
    }
  }

  return (
    <aside aria-label="Tìm bài" className="article-side">
      <section aria-labelledby="standalone-find-title" className="side-box">
        <h2 id="standalone-find-title">Tìm trong bài viết</h2>
        <p>Gõ câu hỏi của bạn; trang Tìm kiếm mở sẵn với lọc Bài viết.</p>
        <form role="search" onSubmit={search}>
          <input aria-label="Điều bạn muốn tìm" maxLength={300} name="q" placeholder="Bạn muốn hỏi gì?" type="search" />
          <button type="submit">Tìm</button>
        </form>
      </section>
      {groups.length > 0 && (
        <nav aria-labelledby="standalone-letters-title" className="side-box letters">
          <h2 id="standalone-letters-title">Nhảy tới chữ cái</h2>
          <p>{wholeList ? 'Trong danh sách này' : `Trong trang này (${rangeOf(groups)})`}</p>
          <ul>
            {groups.map((group, index) => (
              <li key={letterGroupId(index)}>
                <a href={`#${letterGroupId(index)}`}>{group.letter}</a>
              </li>
            ))}
          </ul>
        </nav>
      )}
    </aside>
  )
}

/** First and last letter of a page, as "A → K". */
function rangeOf(groups: LetterGroup[]): string {
  return `${groups[0].letter} → ${groups[groups.length - 1].letter}`
}
