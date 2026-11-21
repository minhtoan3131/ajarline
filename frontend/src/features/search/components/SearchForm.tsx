import { useState, type FormEvent } from 'react'

import type { PublicContentType } from '../../topic-browsing/model/publicTopic'
import type { SearchFailure } from '../model/searchFailure'
import { SEARCH_TYPE_OPTIONS, selectedTypesOf, typesParamOf, type SearchQuery } from '../model/searchQuery'

const MAX_QUERY_LENGTH = 300

interface SearchFormProps {
  query: SearchQuery
  failure: SearchFailure | null
  onSearch: (query: SearchQuery) => void
}

export function SearchForm({ query, failure, onSearch }: SearchFormProps) {
  const [text, setText] = useState(query.q)
  const [selected, setSelected] = useState<PublicContentType[]>(() => selectedTypesOf(query.typesParam))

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

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const q = text.trim()
    if (q === '') {
      return
    }
    onSearch({ q, typesParam: typesParamOf(selected) })
  }

  return (
    <form className="reader-search-form" role="search" onSubmit={submit}>
      <div className="reader-search-row">
        <input
          type="search"
          name="q"
          className="reader-search-input"
          aria-label="Từ khóa tìm kiếm"
          placeholder="Tìm kiến thức, chủ đề hoặc vấn đề…"
          autoComplete="off"
          maxLength={MAX_QUERY_LENGTH}
          value={text}
          onChange={(event) => setText(event.target.value)}
          aria-invalid={failure === 'query'}
          aria-describedby={failure === 'query' ? 'search-query-error' : undefined}
        />
        <button type="submit" className="reader-search-submit">
          Tìm kiếm
        </button>
      </div>
      {failure === 'query' && (
        <p id="search-query-error" className="reader-search-error" role="alert">
          Từ khóa cần có từ 1 đến 300 ký tự. Hãy sửa lại rồi tìm tiếp.
        </p>
      )}
      <p className="reader-search-hint">Có thể tìm bằng tiếng Việt có dấu hoặc không dấu, hoặc bằng thuật ngữ tiếng Anh.</p>
      <fieldset className="reader-search-filters">
        <legend>Loại nội dung</legend>
        <div className="reader-search-filter-list">
          {SEARCH_TYPE_OPTIONS.map((option) => (
            <label key={option.token} className="reader-search-filter">
              <input
                type="checkbox"
                checked={selected.includes(option.token)}
                onChange={() => toggle(option.token)}
              />
              {option.label}
            </label>
          ))}
        </div>
        {failure === 'types' && (
          <p className="reader-search-error" role="alert">
            Bộ lọc loại nội dung chưa hợp lệ. Hãy chọn lại bộ lọc rồi tìm tiếp.
          </p>
        )}
        <p className="reader-search-hint">Không chọn loại nào nghĩa là tìm trong toàn bộ nội dung công khai.</p>
      </fieldset>
    </form>
  )
}
