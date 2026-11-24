import { useRef, useState } from 'react'
import { Link } from 'react-router'

import type { PublicTopicRef } from '../features/topic-browsing/model/publicTopic'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { useTopicIndex, type TopicIndexState } from '../features/topic-browsing/useTopicIndex'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import './TopicIndexPage.css'

const INTRO_LEAD = 'Chọn điều bạn quan tâm, rồi đọc mọi nội dung Ajarline đã gắn với chủ đề đó.'

/** What a reader finds inside a Topic: the three public content types. */
const CONTENT_TYPES = [
  { name: 'Series', text: 'học theo trình tự, từ nền tảng đến ví dụ' },
  { name: 'Bài viết', text: 'đọc gọn một vấn đề cụ thể' },
  { name: 'Tin công nghệ', text: 'cập nhật có nguồn rõ ràng' },
]

/** Flat fills cycled by A–Z position, so a Topic keeps its tone while the list is filtered. */
const TONES = ['sage', 'sand', 'stone', 'aqua'] as const

type Tone = (typeof TONES)[number]
type Span = 'wide' | 'narrow' | 'full'

/** Folds case and Vietnamese marks, so "chu de" finds "Chủ đề". */
function normalize(text: string): string {
  return text
    .normalize('NFD')
    .replace(/[̀-ͯ]/g, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .toLowerCase()
}

/**
 * Width of the k-th visible Topic. Rows alternate wide–narrow and narrow–wide,
 * so no Topic looks more important because of where the grid puts it; a Topic
 * left alone on the last row takes the full width.
 */
function spanOf(k: number, visible: number): Span {
  const column = k % 2
  if (column === 0 && k === visible - 1) {
    return 'full'
  }
  const evenRow = Math.floor(k / 2) % 2 === 0
  return (column === 0) === evenRow ? 'wide' : 'narrow'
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
        <aside className="after-directory" aria-label="Tìm theo từ khóa">
          <div className="shell after-inner">
            <p>Một nội dung có thể thuộc nhiều chủ đề. Biết chính xác điều cần tìm?</p>
            <Link to="/search">Tìm theo từ khóa</Link>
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
        <div className="intro-main">
          <h1 id="topic-hub-title">Chủ đề công nghệ</h1>
          <p className="intro-lead">{INTRO_LEAD}</p>
        </div>
        <div className="intro-aside">
          <h2>Trong mỗi chủ đề</h2>
          <dl>
            {CONTENT_TYPES.map((type) => (
              <div key={type.name}>
                <dt>{type.name}</dt>
                <dd>{type.text}</dd>
              </div>
            ))}
          </dl>
        </div>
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

  let shown = 0

  return (
    <section aria-labelledby="topic-directory-title" className="directory">
      <div className="shell">
        <div className="directory-head">
          <div>
            <h2 id="topic-directory-title">Các chủ đề hiện có</h2>
            {state.status === 'ready' && topics.length > 0 && (
              <p aria-live="polite" className="directory-count">
                {visible} chủ đề, xếp theo A–Z
              </p>
            )}
          </div>
          {state.status === 'ready' && topics.length > 0 && (
            <label className="topic-search">
              <svg aria-hidden="true" fill="none" height="18" viewBox="0 0 24 24" width="18">
                <circle cx="10.5" cy="10.5" r="7.2" stroke="currentColor" strokeWidth="1.8" />
                <path d="m16 16 5 5" stroke="currentColor" strokeLinecap="round" strokeWidth="1.8" />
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
            <div className="topic-grid" role="list" aria-label="Các chủ đề">
              {topics.map((topic, index) => {
                const span = matches[index] ? spanOf(shown++, visible) : 'narrow'
                return (
                  <TopicItem
                    key={topic.id}
                    topic={topic}
                    tone={TONES[index % TONES.length]}
                    span={span}
                    hidden={!matches[index]}
                  />
                )
              })}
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
 * One Topic. The list response has no Topic description, so the item carries
 * the name, its index letter and a way in. The name is the only link; its hit
 * area covers the whole item.
 */
function TopicItem({
  topic,
  tone,
  span,
  hidden,
}: {
  topic: PublicTopicRef
  tone: Tone
  span: Span
  hidden: boolean
}) {
  return (
    <article className={`topic-item is-${span} tone-${tone}`} role="listitem" hidden={hidden}>
      <span aria-hidden="true" className="topic-letter">
        {topic.name.charAt(0).toUpperCase()}
      </span>
      <h3>
        <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
      </h3>
      <span aria-hidden="true" className="topic-go">
        <svg fill="none" height="20" viewBox="0 0 24 24" width="20">
          <path d="M5 12h14m-6-6 6 6-6 6" stroke="currentColor" strokeLinecap="round" strokeLinejoin="round" strokeWidth="1.8" />
        </svg>
      </span>
    </article>
  )
}
