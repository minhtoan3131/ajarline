import { useState, type FormEvent, type ReactNode } from 'react'
import { Link, useNavigate } from 'react-router'

import { standaloneIndexPath } from '../features/article-browsing/articleRoutes'
import { StandaloneArticleEntry } from '../features/article-browsing/components/StandaloneArticleEntry'
import { useStandaloneIndex } from '../features/article-browsing/useStandaloneIndex'
import { SeriesIndexEntry } from '../features/learning-navigation/components/SeriesIndexEntry'
import { seriesIndexPath } from '../features/learning-navigation/learningRoutes'
import { useSeriesIndex } from '../features/learning-navigation/useSeriesIndex'
import { NewsIndexEntry } from '../features/news-reading/components/NewsIndexEntry'
import { newsIndexPath } from '../features/news-reading/newsRoutes'
import { useNewsIndex } from '../features/news-reading/useNewsIndex'
import { searchParamsOf } from '../features/search/model/searchQuery'
import type { PublicTopicRef } from '../features/topic-browsing/model/publicTopic'
import { topicHomePath } from '../features/topic-browsing/topicRoutes'
import { useTopicIndex, type TopicIndexState } from '../features/topic-browsing/useTopicIndex'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderShelf } from '../shared/ui/ReaderShelf'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'

// Static text of the Home page. Edit the words here.
const HERO_LABEL = 'Đọc và tự học công nghệ'
const HERO_LEAD =
  'Học liệu có thứ tự, bài viết tự đứng vững và tin công nghệ kèm nguồn gốc. Bằng tiếng Việt, không cần tài khoản.'
const ABOUT_TITLE = 'Một người viết và biên tập'
const ABOUT_TEXT =
  'Ajarline do một người viết và biên tập toàn bộ nội dung. Hiểu kỹ một điều được đặt cao hơn việc theo kịp mọi thứ đang xảy ra.'
const ABOUT_LINK = 'Đọc thêm về Ajarline'
const FIND_TITLE = 'Bạn muốn hiểu điều gì?'
const FIND_TEXT = 'Bắt đầu bằng một khái niệm, một công nghệ hoặc một câu hỏi cụ thể.'
const FIND_HINT = 'Tìm trong bài viết, Module, Series và tin công nghệ.'

/** Items per shelf. The server accepts 1 to 50 for each collection. */
const HOME_SHELF_SIZE = 3
const TOPIC_INDEX_PATH = '/topics'

/** What a shelf shows. Loading and empty both show nothing. */
type HomeShelf<T> = { kind: 'hidden' } | { kind: 'failed' } | { kind: 'items'; items: T[] }

/** The one rule for every shelf: empty hides, failed shows an error, loading waits. */
function shelfOf<T>(status: 'loading' | 'failed' | 'loaded', items: T[]): HomeShelf<T> {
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

function shelfOfCollection<T>(state: CollectionState<T>): HomeShelf<T> {
  return state.status === 'found' ? shelfOf('loaded', state.collection.items) : shelfOf(state.status, [])
}

function shelfOfTopics(state: TopicIndexState): HomeShelf<PublicTopicRef> {
  return state.status === 'ready' ? shelfOf('loaded', state.topics) : shelfOf(state.status, [])
}

/**
 * Home. Each shelf loads on its own, so one failed request never hides the
 * others. An entry link shows only when its shelf has items.
 */
export function HomePage() {
  const topics = useTopicIndex()
  const series = useSeriesIndex(0, HOME_SHELF_SIZE)
  const standalone = useStandaloneIndex(0, HOME_SHELF_SIZE)
  const news = useNewsIndex(0, HOME_SHELF_SIZE)

  const topicShelf = shelfOfTopics(topics.state)
  const seriesShelf = shelfOfCollection(series.state)
  const standaloneShelf = shelfOfCollection(standalone.state)
  const newsShelf = shelfOfCollection(news.state)

  const entries: { to: string; label: string }[] = []
  if (seriesShelf.kind === 'items') {
    entries.push({ to: seriesIndexPath(), label: 'Học theo Series' })
  }
  if (standaloneShelf.kind === 'items') {
    entries.push({ to: standaloneIndexPath(), label: 'Bài viết độc lập' })
  }
  if (topicShelf.kind === 'items') {
    entries.push({ to: TOPIC_INDEX_PATH, label: 'Chủ đề' })
  }
  if (newsShelf.kind === 'items') {
    entries.push({ to: newsIndexPath(), label: 'Tin công nghệ' })
  }

  return (
    <ReaderPage width="hub">
      <title>Ajarline</title>
      <div className="reader-home">
        <section className="reader-home-hero" aria-labelledby="home-title">
          <span className="reader-eyebrow">{HERO_LABEL}</span>
          <h1 id="home-title">Ajarline</h1>
          <p className="reader-home-lead">{HERO_LEAD}</p>
          {entries.length > 0 && (
            <ul className="reader-home-entries" aria-label="Lối vào">
              {entries.map((entry) => (
                <li key={entry.to}>
                  <Link to={entry.to} className="reader-home-entry">
                    {entry.label}
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </section>

        <HomeShelfView
          id="home-series"
          title="Series"
          shelf={seriesShelf}
          all={{ to: seriesIndexPath(), label: 'Xem tất cả Series' }}
          failureText="Không tải được Series do lỗi kết nối hoặc máy chủ."
          onRetry={series.retry}
          renderItems={(items) => (
            <ul className="reader-content-list" aria-label="Series mới">
              {items.map((item) => (
                <SeriesIndexEntry key={item.id} series={item} headingLevel="h3" />
              ))}
            </ul>
          )}
        />

        <HomeShelfView
          id="home-standalone"
          title="Bài viết độc lập"
          shelf={standaloneShelf}
          all={{ to: standaloneIndexPath(), label: 'Xem tất cả bài viết' }}
          failureText="Không tải được bài viết độc lập do lỗi kết nối hoặc máy chủ."
          onRetry={standalone.retry}
          renderItems={(items) => (
            <ul className="reader-content-list" aria-label="Bài viết độc lập mới">
              {items.map((item) => (
                <StandaloneArticleEntry key={item.id} article={item} headingLevel="h3" />
              ))}
            </ul>
          )}
        />

        <HomeShelfView
          id="home-topics"
          title="Chủ đề"
          shelf={topicShelf}
          all={{ to: TOPIC_INDEX_PATH, label: 'Xem tất cả chủ đề' }}
          failureText="Không tải được chủ đề do lỗi kết nối hoặc máy chủ."
          onRetry={topics.retry}
          renderItems={(items) => (
            <ul className="reader-topic-list" aria-label="Các chủ đề">
              {items.map((topic) => (
                <li key={topic.id}>
                  <Link to={topicHomePath(topic.slug)} className="reader-topic-link">
                    {topic.name}
                  </Link>
                </li>
              ))}
            </ul>
          )}
        />

        <HomeShelfView
          id="home-news"
          title="Tin công nghệ"
          shelf={newsShelf}
          all={{ to: newsIndexPath(), label: 'Xem tất cả tin' }}
          failureText="Không tải được tin do lỗi kết nối hoặc máy chủ."
          onRetry={news.retry}
          renderItems={(items) => (
            <ul className="reader-content-list" aria-label="Tin mới">
              {items.map((item) => (
                <NewsIndexEntry key={item.id} news={item} headingLevel="h3" />
              ))}
            </ul>
          )}
        />

        <section className="reader-home-about" aria-labelledby="home-about-title">
          <h2 id="home-about-title">{ABOUT_TITLE}</h2>
          <p>{ABOUT_TEXT}</p>
          <Link to="/about" className="reader-shelf-link">
            {ABOUT_LINK}
          </Link>
        </section>

        <section className="reader-home-find" aria-labelledby="home-find-title">
          <h2 id="home-find-title">{FIND_TITLE}</h2>
          <p>{FIND_TEXT}</p>
          <HomeSearch />
        </section>
      </div>
    </ReaderPage>
  )
}

interface HomeShelfViewProps<T> {
  id: string
  title: string
  shelf: HomeShelf<T>
  all: { to: string; label: string }
  failureText: string
  onRetry: () => void
  renderItems: (items: T[]) => ReactNode
}

function HomeShelfView<T>({ id, title, shelf, all, failureText, onRetry, renderItems }: HomeShelfViewProps<T>) {
  if (shelf.kind === 'hidden') {
    return null
  }
  return (
    <ReaderShelf id={id} title={title} action={shelf.kind === 'items' ? all : undefined}>
      {shelf.kind === 'failed' ? (
        <ReaderStateBlock kind="error" compact text={failureText} onRetry={onRetry} />
      ) : (
        renderItems(shelf.items)
      )}
    </ReaderShelf>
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
    void navigate({ pathname: '/search', search: searchParamsOf({ q, typesParam: null }).toString() })
  }

  return (
    <form className="reader-home-search" role="search" onSubmit={submit}>
      <div className="reader-search-row">
        <input
          type="search"
          name="q"
          className="reader-search-input"
          aria-label="Từ khóa tìm kiếm"
          placeholder="Ví dụ: Java memory visibility"
          autoComplete="off"
          value={text}
          onChange={(event) => setText(event.target.value)}
        />
        <button type="submit" className="reader-search-submit">
          Tìm kiếm
        </button>
      </div>
      <p className="reader-search-hint">{FIND_HINT}</p>
    </form>
  )
}
