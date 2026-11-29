import { useId, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'

import { searchParamsOf } from '../../search/model/searchQuery'

const SEARCH_PATH = '/search'
/** The Search filter that keeps only News. */
const NEWS_TYPE = 'news'

/** Sends the words to Search with the News filter on. A blank text goes nowhere. */
export function NewsSearch({
  name,
  placeholder,
  hint,
  hideLabel = false,
}: {
  /** The accessible name of the search form. */
  name: string
  placeholder: string
  hint?: string
  hideLabel?: boolean
}) {
  const navigate = useNavigate()
  const inputId = useId()
  const [text, setText] = useState('')

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const q = text.trim()
    if (q === '') {
      return
    }
    void navigate({ pathname: SEARCH_PATH, search: searchParamsOf({ q, typesParam: NEWS_TYPE }).toString() })
  }

  return (
    <form className="news-search" role="search" aria-label={name} onSubmit={submit}>
      <label className={hideLabel ? 'visually-hidden' : undefined} htmlFor={inputId}>
        Tìm một tin cũ hơn
      </label>
      <div className="news-search-row">
        <svg aria-hidden="true" fill="none" viewBox="0 0 20 20">
          <circle cx="8.5" cy="8.5" r="5.5" stroke="currentColor" strokeWidth="1.7" />
          <path d="m13 13 4 4" stroke="currentColor" strokeLinecap="round" strokeWidth="1.7" />
        </svg>
        <input
          autoComplete="off"
          id={inputId}
          name="q"
          onChange={(event) => setText(event.target.value)}
          placeholder={placeholder}
          type="search"
          value={text}
        />
        <button type="submit">Tìm tin</button>
      </div>
      {hint && <p className="news-search-hint">{hint}</p>}
    </form>
  )
}
