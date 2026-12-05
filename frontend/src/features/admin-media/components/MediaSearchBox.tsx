import { useId, useState } from 'react'

import { MAX_MEDIA_SEARCH_LENGTH } from '../model/mediaListState'

export interface MediaSearchBoxProps {
  /** The text of the current query. Change `key` to reset the box when the URL changes. */
  initial: string
  onSearch: (q: string) => void
}

export function MediaSearchBox({ initial, onSearch }: MediaSearchBoxProps) {
  const inputId = useId()
  const [text, setText] = useState(initial)

  return (
    <form
      className="content-search"
      role="search"
      aria-label="Tìm ảnh"
      onSubmit={(event) => {
        event.preventDefault()
        onSearch(text.trim())
      }}
    >
      <label htmlFor={inputId}>Tìm theo alt, credit hoặc ghi chú</label>
      <input
        id={inputId}
        type="search"
        className="admin-input"
        value={text}
        maxLength={MAX_MEDIA_SEARCH_LENGTH}
        onChange={(event) => setText(event.target.value)}
      />
      <button type="submit" className="admin-button admin-button-primary">
        Tìm
      </button>
      {text !== '' && (
        <button
          type="button"
          className="admin-button admin-button-quiet"
          onClick={() => {
            setText('')
            if (initial !== '') {
              onSearch('')
            }
          }}
        >
          Bỏ chữ tìm
        </button>
      )}
    </form>
  )
}
