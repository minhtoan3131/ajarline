import { Fragment, useRef, useState } from 'react'
import { Link } from 'react-router'

import type { PublicTopicRef } from '../features/topic-browsing/model/publicTopic'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { useTopicIndex, type TopicIndexState } from '../features/topic-browsing/useTopicIndex'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import './TopicIndexPage.css'

const INTRO_EYEBROW = 'Khám phá / theo chủ đề'
const INTRO_LEAD =
  'Một cách khác để bắt đầu từ điều bạn quan tâm. Mỗi chủ đề tập hợp các nội dung được tác giả gắn nhãn — có thể là Series, bài viết độc lập hoặc Tin công nghệ.'
const ASIDE_LABEL = 'Một điểm vào, nhiều cách đọc'
const ASIDE_TEXT =
  'Chủ đề không phải một lộ trình học bắt buộc. Mở một chủ đề để xem những nội dung khác loại nhưng cùng liên quan.'
const CONTENT_TYPES = ['Series', 'Bài viết', 'Tin công nghệ']
const DIRECTORY_KICKER = 'Chủ đề / A–Z'
const DIRECTORY_TITLE = 'Các chủ đề hiện có'
const DIRECTORY_SUB = 'Chọn một chủ đề để khám phá nội dung liên quan.'
const TOOL_DESCRIPTION = 'Mở một chủ đề để xem các nội dung được gắn nhãn liên quan.'
const AFTER_TEXT =
  'Cùng một nội dung có thể thuộc nhiều chủ đề. Nếu đã biết chính xác điều mình cần, bạn cũng có thể tìm trực tiếp theo từ khóa.'

/** Folds case and Vietnamese marks, so "chu de" finds "Chủ đề". */
function normalize(text: string): string {
  return text
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .toLowerCase()
}

function twoDigits(value: number): string {
  return String(value).padStart(2, '0')
}

/**
 * Topic Hub. The server returns every Topic with public content, sorted by
 * name, so the page can count and filter them without another request.
 */
export function TopicIndexPage() {
  const { state, retry } = useTopicIndex()

  return (
    <ReaderPage width="full">
      <title>Chủ đề · Ajarline</title>
      <div className="reader-topic-hub">
        <TopicHubIntro />
        <TopicDirectory state={state} onRetry={retry} />
        <aside className="after-directory">
          <div className="shell after-inner">
            <p>{AFTER_TEXT}</p>
            <Link to="/search">Đi đến Tìm kiếm ↗</Link>
          </div>
        </aside>
      </div>
    </ReaderPage>
  )
}

function TopicHubIntro() {
  return (
    <section aria-labelledby="topic-hub-title" className="intro">
      <div className="shell intro-grid">
        <div>
          <span className="eyebrow">{INTRO_EYEBROW}</span>
          <h1 id="topic-hub-title">Chủ đề công nghệ</h1>
          <p className="intro-lead">{INTRO_LEAD}</p>
        </div>
        <aside aria-label="Về cách tổ chức chủ đề" className="intro-aside">
          <span className="aside-label">{ASIDE_LABEL}</span>
          <p>{ASIDE_TEXT}</p>
          <div className="type-flow">
            {CONTENT_TYPES.map((type, index) => (
              <Fragment key={type}>
                {index > 0 && <i aria-hidden="true" />}
                <span>{type}</span>
              </Fragment>
            ))}
          </div>
        </aside>
      </div>
    </section>
  )
}

function TopicDirectory({ state, onRetry }: { state: TopicIndexState; onRetry: () => void }) {
  const [query, setQuery] = useState('')
  const inputRef = useRef<HTMLInputElement>(null)

  const topics = state.status === 'ready' ? state.topics : []
  const needle = normalize(query.trim())
  const matches = topics.map((topic) => !needle || normalize(topic.name).includes(needle))
  const visible = matches.filter(Boolean).length

  function resetSearch() {
    setQuery('')
    inputRef.current?.focus()
  }

  const gridClass = [
    'topic-grid',
    visible > 1 && visible < topics.length ? 'is-filtered' : '',
    visible === 1 ? 'is-single' : '',
  ]
    .filter(Boolean)
    .join(' ')

  return (
    <section aria-labelledby="topic-directory-title" className="directory">
      <div className="shell">
        <div className="directory-head">
          <div>
            <span className="directory-kicker">{DIRECTORY_KICKER}</span>
            <h2 id="topic-directory-title">{DIRECTORY_TITLE}</h2>
            <p className="directory-sub">{DIRECTORY_SUB}</p>
          </div>
          {state.status === 'ready' && (
            <span aria-live="polite" className="directory-count">
              <strong>{twoDigits(visible)}</strong> chủ đề
            </span>
          )}
        </div>

        {state.status === 'loading' && (
          <div className="directory-state">
            <ReaderStateBlock kind="loading" text="Đang tải danh sách chủ đề…" compact />
          </div>
        )}
        {state.status === 'failed' && (
          <div className="directory-state">
            <ReaderStateBlock
              kind="error"
              text="Không tải được danh sách chủ đề do lỗi kết nối hoặc máy chủ."
              onRetry={onRetry}
              compact
            />
          </div>
        )}
        {state.status === 'ready' && topics.length === 0 && (
          <div className="directory-state">
            <ReaderStateBlock kind="empty" text="Chưa có chủ đề nào có nội dung công khai." compact />
          </div>
        )}

        {topics.length > 0 && (
          <>
            <div className="directory-tools">
              <span className="tool-description">{TOOL_DESCRIPTION}</span>
              <label className="topic-search">
                <svg aria-hidden="true" fill="none" height="16" viewBox="0 0 24 24" width="16">
                  <circle cx="10.5" cy="10.5" r="7.2" stroke="currentColor" strokeWidth="1.6" />
                  <path d="m16 16 5 5" stroke="currentColor" strokeLinecap="round" strokeWidth="1.6" />
                </svg>
                <input
                  ref={inputRef}
                  aria-label="Tìm tên chủ đề"
                  autoComplete="off"
                  placeholder="Tìm tên chủ đề"
                  type="search"
                  value={query}
                  onChange={(event) => setQuery(event.target.value)}
                />
                <button
                  aria-label="Xóa tìm kiếm"
                  className="search-clear"
                  hidden={!query}
                  type="button"
                  onClick={resetSearch}
                >
                  ×
                </button>
              </label>
            </div>
            <div className={gridClass} role="list" aria-label="Các chủ đề">
              {topics.map((topic, index) => (
                <TopicItem key={topic.id} topic={topic} position={index + 1} hidden={!matches[index]} />
              ))}
            </div>
            {visible === 0 && (
              <div className="empty" role="status">
                <h3>Chưa thấy chủ đề phù hợp</h3>
                <p>Thử từ khóa khác hoặc xóa tìm kiếm để xem tất cả chủ đề.</p>
                <button type="button" onClick={resetSearch}>
                  Xem tất cả chủ đề
                </button>
              </div>
            )}
          </>
        )}
      </div>
    </section>
  )
}

/**
 * One Topic. The list response has no Topic description, so the item shows
 * only the name; the layout keeps the same height.
 */
function TopicItem({ topic, position, hidden }: { topic: PublicTopicRef; position: number; hidden: boolean }) {
  const path = topicHomePath(topic.slug)

  return (
    <article className="topic-item" role="listitem" hidden={hidden}>
      <div>
        <div className="topline">
          <span>{twoDigits(position)} / Chủ đề</span>
          <span aria-hidden="true">{topic.name.charAt(0).toUpperCase()}</span>
        </div>
        <h3>
          <Link to={path}>{topic.name}</Link>
        </h3>
      </div>
      <div className="item-bottom">
        <span className="item-note">Khám phá liên quan</span>
        <Link className="item-action" to={path} aria-label={`Mở chủ đề ${topic.name}`}>
          Mở chủ đề <span aria-hidden="true">↗</span>
        </Link>
      </div>
    </article>
  )
}
