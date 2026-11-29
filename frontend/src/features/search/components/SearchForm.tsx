import { useRef, useState, type FormEvent } from 'react'

import type { PublicContentType } from '../../topic-browsing/model/publicTopic'
import type { SearchFailure } from '../model/searchFailure'
import { SEARCH_TYPE_OPTIONS, selectedTypesOf, typesParamOf, type SearchQuery } from '../model/searchQuery'
import { useCompactSearchBar } from '../useCompactSearchBar'
import { SearchTypeMark } from './SearchTypeMark'

const MAX_QUERY_LENGTH = 300

/** Ways of asking that all work: with marks, without, and mixed with English. */
const EXAMPLES = [
  'vì sao biến volatile không đủ để đếm đúng',
  'xu ly dong thoi java',
  'index PostgreSQL chậm khi nào',
]

interface SearchFormProps {
  query: SearchQuery
  failure: SearchFailure | null
  onSearch: (query: SearchQuery) => void
}

/**
 * The query box, the type chips and example questions. The box and the chips
 * close up into a bar under the header as the page scrolls. The chips only prepare the next search:
 * like the query, they apply when the form is sent, so the URL stays the one
 * source of truth. "Tất cả" is pressed when no type is, and pressing it drops
 * every type.
 */
export function SearchForm({ query, failure, onSearch }: SearchFormProps) {
  const [text, setText] = useState(query.q)
  const [selected, setSelected] = useState<PublicContentType[]>(() => selectedTypesOf(query.typesParam))
  const inputRef = useRef<HTMLInputElement>(null)
  const slotRef = useRef<HTMLDivElement>(null)
  useCompactSearchBar(slotRef)

  // The address bar is the source of truth. When it changes (Back, a shared
  // link), the fields follow it. Setting state while rendering is allowed here
  // because it only repeats the render once.
  const urlKey = `${query.q}|${query.typesParam ?? ''}`
  const [shownKey, setShownKey] = useState(urlKey)
  if (shownKey !== urlKey) {
    setShownKey(urlKey)
    setText(query.q)
    setSelected(selectedTypesOf(query.typesParam))
  }

  function toggle(token: PublicContentType) {
    setSelected((current) => (current.includes(token) ? current.filter((item) => item !== token) : [...current, token]))
  }

  function clearText() {
    setText('')
    inputRef.current?.focus()
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const q = text.trim()
    if (q === '') {
      return
    }
    onSearch({ q, typesParam: typesParamOf(selected) })
  }

  /** An example only fills the box; the Reader still sends the search. */
  function fill(example: string) {
    setText(example)
    inputRef.current?.focus()
  }

  return (
    <form className="search-form" role="search" onSubmit={submit}>
      {/* The box and the filter dock under the header and close up as the page scrolls on. */}
      <div className="search-bar-slot" ref={slotRef}>
        <div className="search-bar">
          <div className="search-row">
            <div className="search-input-wrap">
              <input
                ref={inputRef}
                id="search-input"
                type="search"
                name="q"
                className="search-input"
                aria-label="Từ khóa tìm kiếm"
                placeholder="Bạn đang muốn hiểu điều gì?"
                autoComplete="off"
                maxLength={MAX_QUERY_LENGTH}
                value={text}
                onChange={(event) => setText(event.target.value)}
                aria-invalid={failure === 'query'}
                aria-describedby={failure === 'query' ? 'search-query-error search-filter-note' : 'search-filter-note'}
              />
              {text !== '' && (
                <button aria-label="Xóa từ khóa" className="clear-query" type="button" onClick={clearText}>
                  <svg aria-hidden="true" fill="none" height="16" viewBox="0 0 16 16" width="16">
                    <path d="M4 4l8 8M12 4l-8 8" stroke="currentColor" strokeLinecap="round" strokeWidth="1.8" />
                  </svg>
                </button>
              )}
            </div>
            <button className="search-submit reader-button reader-button-lamp" type="submit">
              Tìm kiếm
            </button>
          </div>
          {failure === 'query' && (
            <p id="search-query-error" className="search-error" role="alert">
              Từ khóa cần có từ 1 đến 300 ký tự. Hãy sửa lại rồi tìm tiếp.
            </p>
          )}
          <div aria-labelledby="search-filter-heading" className="filter-controls" role="group">
            <span className="filter-heading" id="search-filter-heading">
              Loại nội dung
            </span>
            <FilterChip label="Tất cả" pressed={selected.length === 0} onPress={() => setSelected([])} />
            {SEARCH_TYPE_OPTIONS.map((option) => (
              <FilterChip
                key={option.token}
                label={option.label}
                pressed={selected.includes(option.token)}
                type={option.token}
                onPress={() => toggle(option.token)}
              />
            ))}
          </div>
          {failure === 'types' && (
            <p className="search-error" role="alert">
              Bộ lọc loại nội dung chưa hợp lệ. Hãy chọn lại bộ lọc rồi tìm tiếp.
            </p>
          )}
        </div>
      </div>
      <p className="filter-note" id="search-filter-note">
        Chọn được nhiều loại. Bộ lọc áp dụng khi bạn bấm Tìm kiếm.
      </p>
      <div className="search-examples">
        <p>
          <b>Gõ như bạn vẫn hỏi.</b> Có dấu, không dấu, Việt hay Anh đều được. Bấm một câu để điền vào ô.
        </p>
        <ul aria-label="Câu ví dụ">
          {EXAMPLES.map((example) => (
            <li key={example}>
              <button type="button" onClick={() => fill(example)}>
                {example}
              </button>
            </li>
          ))}
        </ul>
      </div>
    </form>
  )
}

function FilterChip({
  label,
  pressed,
  type,
  onPress,
}: {
  label: string
  pressed: boolean
  type?: PublicContentType
  onPress: () => void
}) {
  return (
    <button aria-pressed={pressed} className="filter" type="button" onClick={onPress}>
      <svg aria-hidden="true" className="filter-check" fill="none" height="14" viewBox="0 0 14 14" width="14">
        <path d="M3 7.2l2.6 2.6L11 4.4" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="1.8" />
      </svg>
      {type && <SearchTypeMark type={type} />}
      {label}
    </button>
  )
}
