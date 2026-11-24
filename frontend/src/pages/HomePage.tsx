import { useState, type FormEvent, type ReactNode } from 'react'
import { Link, useNavigate } from 'react-router'

import type { ArticleSummary } from '../features/article-browsing/model/articleCollection'
import { standaloneIndexPath } from '../features/article-browsing/articleRoutes'
import { useStandaloneIndex } from '../features/article-browsing/useStandaloneIndex'
import { articlePath } from '../features/article-reading/articleRoutes'
import type { SeriesSummary } from '../features/learning-navigation/model/seriesCollection'
import { modulePath, seriesIndexPath, seriesPath } from '../features/learning-navigation/learningRoutes'
import { usePublicSeries } from '../features/learning-navigation/usePublicSeries'
import { useSeriesIndex } from '../features/learning-navigation/useSeriesIndex'
import type { NewsSummary } from '../features/news-reading/model/newsCollection'
import { newsIndexPath, newsPath } from '../features/news-reading/newsRoutes'
import { useNewsIndex } from '../features/news-reading/useNewsIndex'
import { searchParamsOf } from '../features/search/model/searchQuery'
import type { PublicTopicRef } from '../features/topic-browsing/model/publicTopic'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { useTopicIndex, type TopicIndexState } from '../features/topic-browsing/useTopicIndex'
import { formatReaderDate, formatReaderShortDate } from '../shared/lib/formatReaderDate'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import doorAjarImage from '../shared/assets/door-ajar.webp'
import './HomePage.css'

// Static text of the Home page. Edit the words here.
const HERO_TITLE_LINES = ['Hiểu một điều.', 'Rồi đi tiếp từ đó.']
const HERO_TAGLINE = 'Học liệu và tin công nghệ bằng tiếng Việt, giải thích đủ chậm cho người mới.'
const ABOUT_TEXT = 'Ajarline do một người viết và biên tập. Mọi nội dung đọc tự do, không cần tài khoản.'

/** Items each block asks for. The server accepts 1 to 50. */
const SERIES_SIZE = 3
const STANDALONE_SIZE = 3
const NEWS_SIZE = 3
/** Topics shown in their way; the rest are one click away on the Topic index. */
const TOPIC_LIMIT = 8
const TOPIC_INDEX_PATH = '/topics'
const SEARCH_PATH = '/search'
const ABOUT_PATH = '/about'

/** What a block shows. Loading and empty both show nothing. */
type HomeBlock<T> = { kind: 'hidden' } | { kind: 'failed' } | { kind: 'items'; items: T[] }

/** The one rule for every block: empty hides, failed shows an error, loading waits. */
function blockOf<T>(status: 'loading' | 'failed' | 'loaded', items: T[]): HomeBlock<T> {
  if (status === 'failed') {
    return { kind: 'failed' }
  }
  if (status === 'loading' || items.length === 0) {
    return { kind: 'hidden' }
  }
  return { kind: 'items', items }
}

type CollectionState<T> =
  | { status: 'loading' }
  | { status: 'failed' }
  | { status: 'found'; collection: { items: T[] } }

function blockOfCollection<T>(state: CollectionState<T>): HomeBlock<T> {
  return state.status === 'found' ? blockOf('loaded', state.collection.items) : blockOf(state.status, [])
}

function blockOfTopics(state: TopicIndexState): HomeBlock<PublicTopicRef> {
  return state.status === 'ready' ? blockOf('loaded', state.topics) : blockOf(state.status, [])
}

/** The number of ways in words, for the lead of "where to start". */
const COUNT_WORDS = ['', 'Một', 'Hai', 'Ba', 'Bốn']

function twoDigits(value: number): string {
  return String(value).padStart(2, '0')
}

/**
 * Home is a threshold. The hero is a room at night with its door ajar: the
 * words, the tagline and the search on the left; on the right a picture of
 * the door, light through its gap and on the floor, its foot level with the
 * foot of the search. Below, an amber line lies across the page, the
 * threshold: "ajar" and "line" in one mark. The two sides split 7 to 5. Past
 * the threshold, on paper, is "where to start": up to four ways in, named by what
 * the reader wants, each set in its own rhythm. The Series run wide, side by
 * side, each with its Modules on an amber path; the standalone articles and
 * the Topics share one row, 7 to 5; News closes on a warm band, three
 * across. Nothing moves.
 *
 * Each block loads on its own, so one failed request never hides the others.
 * An empty block hides; a failed one shows an error with its own retry.
 */
export function HomePage() {
  const series = useSeriesIndex(0, SERIES_SIZE)
  const standalone = useStandaloneIndex(0, STANDALONE_SIZE)
  const news = useNewsIndex(0, NEWS_SIZE)
  const topics = useTopicIndex()

  const seriesBlock = blockOfCollection(series.state)
  const standaloneBlock = blockOfCollection(standalone.state)
  const newsBlock = blockOfCollection(news.state)
  const topicBlock = blockOfTopics(topics.state)

  // The ways are numbered in the order they show, so a hidden one leaves no gap.
  const shown = [seriesBlock, standaloneBlock, topicBlock, newsBlock].map((block) => block.kind !== 'hidden')
  const numberOf = (index: number) => shown.slice(0, index + 1).filter(Boolean).length
  const wayCount = numberOf(shown.length - 1)

  return (
    <ReaderPage width="full">
      <title>Ajarline</title>
      <div className="reader-home">
        <section className="hero" aria-labelledby="hero-title">
          <div className="hero-copy">
            <h1 id="hero-title">
              <span className="hero-line">{HERO_TITLE_LINES[0]}</span>{' '}
              <span className="hero-line">{HERO_TITLE_LINES[1]}</span>
            </h1>
            <p className="hero-tagline">{HERO_TAGLINE}</p>
            <HomeSearch />
          </div>
          <HeroDoor />
        </section>

        {shown.some(Boolean) && (
          <section className="start" aria-labelledby="start-title">
            <div className="shell">
              <header className="start-head">
                <h2 id="start-title">Bắt đầu từ đâu</h2>
                <p>{COUNT_WORDS[wayCount]} cách đọc Ajarline, tùy điều bạn đang cần.</p>
              </header>
              <SeriesWay number={numberOf(0)} block={seriesBlock} onRetry={series.retry} />
              {(shown[1] || shown[2]) && (
                <div className="way-pair">
                  <StandaloneWay number={numberOf(1)} block={standaloneBlock} onRetry={standalone.retry} />
                  <TopicWay number={numberOf(2)} block={topicBlock} onRetry={topics.retry} />
                </div>
              )}
            </div>
            <NewsWay number={numberOf(3)} block={newsBlock} onRetry={news.retry} />
          </section>
        )}

        <section className="about-note" aria-labelledby="about-note-title">
          <div className="shell about-inner">
            <h2 id="about-note-title">Về Ajarline</h2>
            <p>{ABOUT_TEXT}</p>
            <Link className="text-link" to={ABOUT_PATH}>
              Đọc câu chuyện Ajarline
            </Link>
          </div>
        </section>
      </div>
    </ReaderPage>
  )
}

/** A compact error in place of a block on paper, with a retry for that block only. */
function BlockError({ text, onRetry }: { text: string; onRetry: () => void }) {
  return <ReaderStateBlock kind="error" compact text={text} onRetry={onRetry} />
}

interface WayProps {
  id: string
  number: number
  title: string
  text: string
  link: { to: string; label: string }
  className: string
  children: ReactNode
}

/**
 * One way in: its number on a short amber mark, what the reader wants in large
 * type, what Ajarline has for it and the way on, then the content itself. The
 * page sets the head across a wide way and stacks it in a narrow one.
 */
function Way({ id, number, title, text, link, className, children }: WayProps) {
  return (
    <section className={`way ${className}`} aria-labelledby={id}>
      <div className="way-head">
        <span aria-hidden="true" className="way-number">
          {twoDigits(number)}
        </span>
        <h3 id={id}>{title}</h3>
        <p>{text}</p>
        <Link className="text-link" to={link.to}>
          {link.label}
        </Link>
      </div>
      <div className="way-body">{children}</div>
    </section>
  )
}

interface WayBlockProps<T> {
  number: number
  block: HomeBlock<T>
  onRetry: () => void
}

/** Learning in order: every Series the same way, with its Modules as a path. No Series is "featured". */
function SeriesWay({ number, block, onRetry }: WayBlockProps<SeriesSummary>) {
  if (block.kind === 'hidden') {
    return null
  }
  return (
    <Way
      id="series-way-title"
      number={number}
      title="Muốn học có thứ tự"
      text="Học theo Series: mỗi Series đi từ nền tảng, chia thành các Module nối tiếp nhau."
      link={{ to: seriesIndexPath(), label: 'Xem tất cả Series' }}
      className="series-way"
    >
      {block.kind === 'failed' ? (
        <BlockError text="Không tải được Series do lỗi kết nối hoặc máy chủ." onRetry={onRetry} />
      ) : (
        <ul className="series-rows" aria-label="Các Series">
          {block.items.map((item) => (
            <SeriesRow key={item.id} series={item} />
          ))}
        </ul>
      )}
    </Way>
  )
}

/** The Modules are an extra; while they load or when they fail, the Series shows without them and no error. */
function SeriesRow({ series }: { series: SeriesSummary }) {
  const { state } = usePublicSeries(series.slug)
  const modules = state.status === 'found' ? state.series.modules : []

  return (
    <li className="series-row">
      <h4>
        <Link to={seriesPath(series.slug)}>{series.title}</Link>
      </h4>
      <p className="series-summary">{series.summary}</p>
      <p className="series-meta">
        Cập nhật <time dateTime={series.updatedAt}>{formatReaderDate(series.updatedAt)}</time>
        {modules.length > 0 && <span> · {modules.length} Module</span>}
      </p>
      {modules.length > 0 && (
        <ol className="path" aria-label={`Các Module của ${series.title}`}>
          {modules.map((module, index) => (
            <li key={module.id} className="station">
              <span aria-hidden="true" className="station-number">
                {twoDigits(index + 1)}
              </span>
              <Link className="station-title" to={modulePath(module.slug)}>
                {module.title}
              </Link>
            </li>
          ))}
        </ol>
      )}
    </li>
  )
}

function StandaloneWay({ number, block, onRetry }: WayBlockProps<ArticleSummary>) {
  if (block.kind === 'hidden') {
    return null
  }
  return (
    <Way
      id="standalone-way-title"
      number={number}
      title="Có một câu hỏi cụ thể"
      text="Bài viết độc lập: một vấn đề, giải thích trọn trong một bài."
      link={{ to: standaloneIndexPath(), label: 'Xem tất cả bài độc lập' }}
      className="standalone-way"
    >
      {block.kind === 'failed' ? (
        <BlockError text="Không tải được bài viết độc lập do lỗi kết nối hoặc máy chủ." onRetry={onRetry} />
      ) : (
        <ul className="entries" aria-label="Các bài viết độc lập">
          {block.items.map((item) => (
            <li key={item.id} className="entry">
              <h4>
                <Link to={articlePath(item.slug)}>{item.title}</Link>
              </h4>
              <p>{item.summary}</p>
            </li>
          ))}
        </ul>
      )}
    </Way>
  )
}

/**
 * Reading around one subject: the Topics as plain links, each opening its
 * Topic Home, never a search. No Topic colors on Home. A long list stops at a
 * few and the way's link leads to all of them.
 */
function TopicWay({ number, block, onRetry }: WayBlockProps<PublicTopicRef>) {
  if (block.kind === 'hidden') {
    return null
  }
  return (
    <Way
      id="topic-way-title"
      number={number}
      title="Muốn đọc quanh một mảng"
      text="Chủ đề: gom Series, bài viết và tin của cùng một mảng vào một chỗ."
      link={{ to: TOPIC_INDEX_PATH, label: 'Xem tất cả chủ đề' }}
      className="topic-way"
    >
      {block.kind === 'failed' ? (
        <BlockError text="Không tải được chủ đề do lỗi kết nối hoặc máy chủ." onRetry={onRetry} />
      ) : (
        <ul className="topic-rows" aria-label="Các chủ đề">
          {block.items.slice(0, TOPIC_LIMIT).map((topic) => (
            <li key={topic.id}>
              <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
            </li>
          ))}
        </ul>
      )}
    </Way>
  )
}

/** The newest News, on a warm band that sets them apart. No source: the list does not carry it. */
function NewsWay({ number, block, onRetry }: WayBlockProps<NewsSummary>) {
  if (block.kind === 'hidden') {
    return null
  }
  return (
    <div className="news-band">
      <div className="shell">
        <Way
          id="news-way-title"
          number={number}
          title="Muốn biết điều gì đang thay đổi"
          text="Tin công nghệ: tóm tắt ngắn, dẫn về nguồn."
          link={{ to: newsIndexPath(), label: 'Xem tất cả tin công nghệ' }}
          className="news-way"
        >
          {block.kind === 'failed' ? (
            <BlockError text="Không tải được tin do lỗi kết nối hoặc máy chủ." onRetry={onRetry} />
          ) : (
            <ul className="news-columns" aria-label="Tin mới đăng">
              {block.items.map((item) => (
                <li key={item.id} className="news-entry">
                  <time dateTime={item.publishedAt}>{formatReaderShortDate(item.publishedAt)}</time>
                  <h4>
                    <Link to={newsPath(item.slug)}>{item.title}</Link>
                  </h4>
                  <p>{item.summary}</p>
                </li>
              ))}
            </ul>
          )}
        </Way>
      </div>
    </div>
  )
}

/**
 * The door ajar: the same picture as on About (shared/assets), with no frame
 * of its own; the CSS matches its dark to the room's. Decoration only.
 */
function HeroDoor() {
  return (
    <div aria-hidden="true" className="hero-door">
      <img alt="" className="hero-door-image" decoding="async" src={doorAjarImage} />
    </div>
  )
}

/** Sends the words to the Search page. A blank text goes nowhere. */
function HomeSearch() {
  const navigate = useNavigate()
  const [text, setText] = useState('')

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const q = text.trim()
    if (q === '') {
      return
    }
    void navigate({ pathname: SEARCH_PATH, search: searchParamsOf({ q, typesParam: null }).toString() })
  }

  return (
    <form className="search-form" role="search" onSubmit={submit}>
      <div className="search-box">
        <svg aria-hidden="true" className="search-icon" fill="none" height="20" viewBox="0 0 24 24" width="20">
          <circle cx="10.5" cy="10.5" r="7.2" stroke="currentColor" strokeWidth="1.8" />
          <path d="m16 16 5 5" stroke="currentColor" strokeLinecap="round" strokeWidth="1.8" />
        </svg>
        <input
          type="search"
          name="q"
          aria-label="Từ khóa tìm kiếm"
          placeholder="Ví dụ: Java memory visibility"
          autoComplete="off"
          value={text}
          onChange={(event) => setText(event.target.value)}
        />
      </div>
      <button type="submit">Tìm kiếm</button>
    </form>
  )
}
