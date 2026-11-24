import { useRef, useState, type FormEvent } from 'react'

import type { PublicContentType } from '../../topic-browsing/model/publicTopic'
import type { SearchFailure } from '../model/searchFailure'
import { SEARCH_TYPE_OPTIONS, selectedTypesOf, typesParamOf, type SearchQuery } from '../model/searchQuery'

const MAX_QUERY_LENGTH = 300

interface SearchFormProps {
  query: SearchQuery
  failure: SearchFailure | null
  onSearch: (query: SearchQuery) => void
}

/**
 * The query box and the type chips. The chips only prepare the next search:
 * like the query, they apply when the form is sent, so the URL stays the one
 * source of truth. "Tất cả" is pressed when no type is, and pressing it drops
 * every type.
 */
export function SearchForm({ query, failure, onSearch }: SearchFormProps) {
  const [text, setText] = useState(query.q)
  const [selected, setSelected] = useState<PublicContentType[]>(() => selectedTypesOf(query.typesParam))
  const inputRef = useRef<HTMLInputElement>(null)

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

  return (
    <form className="search-form" role="search" onSubmit={submit}>
      <div className="search-row">
        <div className="search-input-wrap">
          <svg aria-hidden="true" className="search-icon" fill="none" height="20" viewBox="0 0 24 24" width="20">
            <circle cx="10.5" cy="10.5" r="7.2" stroke="currentColor" strokeWidth="1.8" />
            <path d="m16 16 5 5" stroke="currentColor" strokeLinecap="round" strokeWidth="1.8" />
          </svg>
          <input
            ref={inputRef}
            id="search-input"
            type="search"
            name="q"
            className="search-input"
            aria-label="Từ khóa tìm kiếm"
            placeholder="Ví dụ: Java memory visibility"
            autoComplete="off"
            maxLength={MAX_QUERY_LENGTH}
            value={text}
            onChange={(event) => setText(event.target.value)}
            aria-invalid={failure === 'query'}
            aria-describedby={failure === 'query' ? 'search-query-error search-hint' : 'search-hint'}
          />
          {text !== '' && (
            <button aria-label="Xóa từ khóa" className="clear-query" type="button" onClick={clearText}>
              <svg aria-hidden="true" fill="none" height="16" viewBox="0 0 16 16" width="16">
                <path d="M4 4l8 8M12 4l-8 8" stroke="currentColor" strokeLinecap="round" strokeWidth="1.8" />
              </svg>
            </button>
          )}
        </div>
        <button className="search-submit" type="submit">
          Tìm kiếm
        </button>
      </div>
      {failure === 'query' && (
        <p id="search-query-error" className="search-error" role="alert">
          Từ khóa cần có từ 1 đến 300 ký tự. Hãy sửa lại rồi tìm tiếp.
        </p>
      )}
      <p id="search-hint" className="search-hint">
        Gõ câu tự nhiên, tiếng Việt có dấu hay không dấu, hoặc thuật ngữ tiếng Anh đều được.
      </p>
      <div className="filter-area">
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
              onPress={() => toggle(option.token)}
            />
          ))}
        </div>
        {failure === 'types' && (
          <p className="search-error" role="alert">
            Bộ lọc loại nội dung chưa hợp lệ. Hãy chọn lại bộ lọc rồi tìm tiếp.
          </p>
        )}
        <p className="filter-note">Chọn được nhiều loại. Bộ lọc áp dụng khi bạn bấm Tìm kiếm.</p>
      </div>
    </form>
  )
}

function FilterChip({ label, pressed, onPress }: { label: string; pressed: boolean; onPress: () => void }) {
  return (
    <button aria-pressed={pressed} className="filter" type="button" onClick={onPress}>
      <svg aria-hidden="true" className="filter-check" fill="none" height="14" viewBox="0 0 14 14" width="14">
        <path d="M3 7.2l2.6 2.6L11 4.4" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="1.8" />
      </svg>
      {label}
    </button>
  )
}
