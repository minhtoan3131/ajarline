import { Fragment, useLayoutEffect, useRef, useState } from 'react'
import { Link } from 'react-router'

import { TopicPeek } from '../features/topic-browsing/components/TopicPeek'
import type { PublicTopicRef } from '../features/topic-browsing/model/publicTopic'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { useTopicIndex, type TopicIndexState } from '../features/topic-browsing/useTopicIndex'
import { illustrations } from '../shared/assets/illustrations'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import { TopicPicture } from '../shared/ui/TopicPicture'
import './TopicIndexPage.css'

const INTRO_LEAD = 'Chọn điều bạn quan tâm, rồi đọc mọi nội dung Ajarline đã gắn với chủ đề đó.'

/** What a reader finds inside a Topic: the three public content types. */
const CONTENT_TYPES = [
  { name: 'Series', picture: illustrations.spotModule, text: 'học theo trình tự, từ nền tảng đến ví dụ' },
  { name: 'Bài viết', picture: illustrations.spotArticle, text: 'đọc gọn một vấn đề cụ thể' },
  { name: 'Tin công nghệ', picture: illustrations.spotNews, text: 'cập nhật có nguồn rõ ràng' },
]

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
 * Topic Index: what a Topic holds, beside the bookshelf, then every Topic as a
 * picture card. The server returns every Topic with public content, sorted by
 * name, so the page can count and filter them without another request.
 */
export function TopicIndexPage() {
  const { state, retry } = useTopicIndex()

  return (
    <ReaderPage width="full">
      <title>Chủ đề · Ajarline</title>
      <div className="reader-learning reader-topic-hub">
        <TopicHubIntro />
        <TopicDirectory state={state} onRetry={retry} />
      </div>
    </ReaderPage>
  )
}

function TopicHubIntro() {
  return (
    <section aria-labelledby="topic-hub-title" className="hub-head">
      <div className="shell hub-head-grid">
        <div>
          <p className="kicker">Kệ chủ đề</p>
          <h1 id="topic-hub-title">Chủ đề công nghệ</h1>
          <p className="lead">{INTRO_LEAD}</p>
          <section aria-labelledby="topic-kinds-title" className="topic-kinds">
            <h2 id="topic-kinds-title">Trong mỗi chủ đề</h2>
            <ul>
              {CONTENT_TYPES.map((type) => (
                <li key={type.name}>
                  <img alt="" decoding="async" height="44" src={type.picture} width="44" />
                  <span>
                    <b>{type.name}</b>
                    <span>{type.text}</span>
                  </span>
                </li>
              ))}
            </ul>
          </section>
        </div>
        <figure aria-hidden="true" className="hub-head-scene">
          <img alt="" decoding="async" fetchPriority="high" height="230" src={illustrations.bookshelf} width="400" />
        </figure>
      </div>
    </section>
  )
}

function TopicDirectory({ state, onRetry }: { state: TopicIndexState; onRetry: () => void }) {
  const [query, setQuery] = useState('')
  const inputRef = useRef<HTMLInputElement>(null)

  const topics = state.status === 'ready' ? state.topics : []
  const needle = normalize(query.trim())
  const visible = topics.filter((topic) => !needle || normalize(topic.name).includes(needle))

  function resetSearch() {
    setQuery('')
    inputRef.current?.focus()
  }

  return (
    <section aria-labelledby="topic-directory-title" className="directory">
      <div className="shell">
        <div className="directory-head">
          <div>
            <h2 id="topic-directory-title">Các chủ đề hiện có</h2>
            {topics.length > 0 && (
              <p aria-live="polite" className="directory-count">
                {needle
                  ? `${visible.length} / ${topics.length} chủ đề khớp "${query.trim()}", xếp theo A–Z`
                  : `${topics.length} chủ đề, xếp theo A–Z`}
              </p>
            )}
          </div>
          {topics.length > 0 && (
            <div className="topic-filter">
              <label htmlFor="topic-filter">Tìm tên chủ đề</label>
              <div>
                <input
                  autoComplete="off"
                  id="topic-filter"
                  placeholder="Ví dụ: java, du lieu"
                  ref={inputRef}
                  type="search"
                  value={query}
                  onChange={(event) => setQuery(event.target.value)}
                />
                <button aria-label="Xóa tìm kiếm" hidden={!query} type="button" onClick={resetSearch}>
                  ×
                </button>
              </div>
            </div>
          )}
        </div>

        {state.status === 'loading' && (
          <>
            <ReaderStateBlock kind="loading" text="Đang tải danh sách chủ đề…" />
            <div aria-hidden="true" className="topic-grid">
              {[1, 2, 3, 4].map((card) => (
                <div className="topic-tile-wait" key={card} />
              ))}
            </div>
          </>
        )}
        {state.status === 'failed' && (
          <ReaderStateBlock
            kind="error"
            text="Không tải được danh sách chủ đề do lỗi kết nối hoặc máy chủ."
            onRetry={onRetry}
          />
        )}
        {state.status === 'ready' && topics.length === 0 && (
          <ReaderStateBlock kind="empty" text="Chưa có chủ đề nào có nội dung công khai." />
        )}

        {topics.length > 0 && visible.length > 0 && <TopicGrid key={needle} topics={visible} />}
        {topics.length > 0 && visible.length === 0 && (
          <div className="topic-no-match" role="status">
            <img alt="" decoding="async" height="240" src={illustrations.stateNoResult} width="360" />
            <div>
              <h3>Chưa thấy chủ đề phù hợp</h3>
              <p>Thử từ khóa khác hoặc xóa tìm kiếm để xem tất cả chủ đề.</p>
              <button className="button-line" type="button" onClick={resetSearch}>
                Xem tất cả chủ đề
              </button>
            </div>
          </div>
        )}

        <aside aria-label="Tìm theo từ khóa" className="directory-foot">
          <p>Một nội dung có thể thuộc nhiều chủ đề. Biết chính xác điều cần tìm?</p>
          <Link className="reader-more" to="/search">
            Tìm theo từ khóa
          </Link>
        </aside>
      </div>
    </section>
  )
}

/** Where the open strip goes: after the last card of the row of the open card. */
interface PeekPlace {
  after: number
  notch: number
}

/**
 * The cards, with at most one quick look open. The strip stands under the row of
 * its card, so the grid is measured: the cards on one row share their top edge.
 */
function TopicGrid({ topics }: { topics: PublicTopicRef[] }) {
  const [open, setOpen] = useState<number | null>(null)
  const [place, setPlace] = useState<PeekPlace | null>(null)
  const cards = useRef<(HTMLLIElement | null)[]>([])
  const buttons = useRef<(HTMLButtonElement | null)[]>([])

  useLayoutEffect(() => {
    if (open === null) {
      setPlace(null)
      return
    }
    function measure() {
      const card = cards.current[open as number]
      if (!card) {
        return
      }
      let after = open as number
      while (cards.current[after + 1] && cards.current[after + 1]!.offsetTop === card.offsetTop) {
        after += 1
      }
      setPlace({ after, notch: card.offsetLeft + card.offsetWidth / 2 - (cards.current[0]?.offsetLeft ?? 0) })
    }
    measure()
    window.addEventListener('resize', measure)
    return () => window.removeEventListener('resize', measure)
  }, [open])

  function close() {
    if (open !== null) {
      buttons.current[open]?.focus()
    }
    setOpen(null)
  }

  return (
    <ul
      aria-label="Các chủ đề"
      className="topic-grid"
      onKeyDown={(event) => {
        if (event.key === 'Escape' && open !== null) {
          close()
        }
      }}
    >
      {topics.map((topic, index) => (
        <Fragment key={topic.id}>
          <li
            className={open === index ? 'topic-tile is-open' : 'topic-tile'}
            ref={(element) => {
              cards.current[index] = element
            }}
          >
            <span aria-hidden="true" className="topic-tile-picture">
              <TopicPicture height={240} sizes="240px" topic={topic} width={240} />
            </span>
            <div className="topic-tile-body">
              {/* The name link covers the card; the quick look button stays above it. */}
              <h3>
                <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
              </h3>
              <button
                aria-controls={open === index ? 'topic-peek' : undefined}
                aria-expanded={open === index}
                aria-label={`Xem nhanh nội dung của ${topic.name}`}
                ref={(element) => {
                  buttons.current[index] = element
                }}
                type="button"
                onClick={() => setOpen(open === index ? null : index)}
              >
                Xem nhanh
              </button>
            </div>
          </li>
          {open !== null && place?.after === index && (
            <TopicPeek key={topics[open].slug} notch={place.notch} topic={topics[open]} onClose={close} />
          )}
        </Fragment>
      ))}
    </ul>
  )
}
