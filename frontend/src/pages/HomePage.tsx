import { useState, type FormEvent, type ReactNode } from 'react'
import { Link, useNavigate } from 'react-router'

import type { ArticleSummary } from '../features/article-browsing/model/articleCollection'
import { standaloneIndexPath } from '../features/article-browsing/articleRoutes'
import { useStandaloneIndex } from '../features/article-browsing/useStandaloneIndex'
import { articlePath } from '../features/article-reading/articleRoutes'
import type { SeriesSummary } from '../features/learning-navigation/model/seriesCollection'
import { seriesIndexPath, seriesPath } from '../features/learning-navigation/learningRoutes'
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
import './HomePage.css'

// Static text of the Home page, taken from the reference page. Edit the words here.
const HERO_LABEL = 'Tri thức công nghệ bằng tiếng Việt'
const HERO_TITLE_LINES = ['Hiểu một điều.', 'Rồi đi tiếp từ đó.']
const HERO_DESCRIPTION =
  'Ajarline là một không gian yên tĩnh để đọc, học và tra cứu công nghệ — với những bài viết được sắp xếp có hệ thống, giải thích đủ chậm để người mới có thể theo kịp.'
const HERO_SMALL = 'Không chạy theo feed. Không ép tiến độ. Chỉ tập trung vào điều đáng hiểu.'
const HERO_CAPTION = 'AJAR / LINE — Một cánh cửa hé mở và vệt sáng nhỏ.'
const LEARN_INDEX = '01 / Học và khám phá'
const LEARN_TITLE = 'Một vài cách để bắt đầu.'
const LEARN_TEXT =
  'Bạn có thể đi theo một lộ trình có thứ tự, đọc một vấn đề độc lập hoặc bắt đầu từ chủ đề đang quan tâm.'
const TOPICS_TITLE = 'Bắt đầu từ điều bạn quan tâm.'
const TOPICS_TEXT = 'Chọn một chủ đề để lần theo các nội dung liên quan.'
const PRINCIPLES_QUOTE =
  'Một website học tập không cần giữ bạn ở lại lâu nhất. Nó cần giúp bạn rời đi với điều gì đó đã hiểu rõ hơn.'
const PRINCIPLES_SOURCE = 'Nguyên tắc trải nghiệm của Ajarline'
const PRINCIPLES = [
  { name: 'Yên tĩnh', text: 'Không feed vô tận, không giật tít.' },
  { name: 'Có cấu trúc', text: 'Biết mình đang ở đâu và nên đi tiếp thế nào.' },
  { name: 'Đủ ấm', text: 'Có người phía sau, nhưng nội dung ở trước.' },
  { name: 'Biết giới hạn', text: 'Dẫn nguồn, nói rõ điều chưa chắc chắn.' },
]
const NEWS_INDEX = '02 / Tin công nghệ'
const NEWS_TITLE = 'Những thay đổi đáng để dừng lại.'
const NEWS_TEXT =
  'Không cần theo kịp mọi cập nhật. Chỉ cần biết điều gì có liên quan, vì sao đáng chú ý và có thể kiểm chứng ở đâu.'
const ORIGIN_INDEX = '03 / Về Ajarline'
const ORIGIN_TITLE = 'Một khoảng học riêng tư, nhưng không đóng kín.'
const ORIGIN_TEXT = [
  'Hình ảnh khởi nguồn của Ajarline là một căn phòng nhỏ vẫn sáng đèn giữa đêm. Một cánh cửa hé mở, và một vệt sáng mảnh đi ra ngoài.',
  'Những gì được học một cách nghiêm túc có thể trở thành tri thức hữu ích khi được chia sẻ cẩn thận.',
]
const ORIGIN_VISUAL = 'AJAR + LINE / HÉ MỞ'
const FIND_INDEX = '04 / Tra cứu'
const FIND_TITLE = 'Bạn đang muốn hiểu điều gì?'
const FIND_TEXT =
  'Có thể bắt đầu bằng một khái niệm, công nghệ hoặc một câu hỏi cụ thể. Không cần tài khoản để đọc.'
const FIND_HINT = 'Tìm trong bài viết, Module, Series và Tin công nghệ.'

/** Items each block shows, as on the reference page. The server accepts 1 to 50. */
const FEATURED_SERIES_SIZE = 1
const STANDALONE_SIZE = 1
const NEWS_SIZE = 2
const SEARCH_PATH = '/search'
const TOPIC_INDEX_PATH = '/topics'
const ABOUT_PATH = '/about'

/** What a block shows. Loading and empty both show nothing. */
type HomeShelf<T> = { kind: 'hidden' } | { kind: 'failed' } | { kind: 'items'; items: T[] }

/** The one rule for every block: empty hides, failed shows an error, loading waits. */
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

/** Two-digit rank, as the reference page numbers its lines. */
function twoDigits(value: number): string {
  return String(value).padStart(2, '0')
}

/**
 * Home, laid out like the reference page. Each block loads on its own, so one
 * failed request never hides the others. A route in "Chọn đường đi" shows only
 * when the block it points to has items.
 */
export function HomePage() {
  const topics = useTopicIndex()
  const series = useSeriesIndex(0, FEATURED_SERIES_SIZE)
  const standalone = useStandaloneIndex(0, STANDALONE_SIZE)
  const news = useNewsIndex(0, NEWS_SIZE)

  const topicShelf = shelfOfTopics(topics.state)
  const seriesShelf = shelfOfCollection(series.state)
  const standaloneShelf = shelfOfCollection(standalone.state)
  const newsShelf = shelfOfCollection(news.state)

  const routes: { anchor: string; label: string }[] = []
  if (seriesShelf.kind === 'items') {
    routes.push({ anchor: '#series', label: 'Học theo Series' })
  }
  if (standaloneShelf.kind === 'items') {
    routes.push({ anchor: '#independent', label: 'Bài độc lập' })
  }
  if (topicShelf.kind === 'items') {
    routes.push({ anchor: '#topics', label: 'Theo Topic' })
  }

  return (
    <ReaderPage width="full">
      <title>Ajarline</title>
      <div className="reader-home">
        <section className="hero" aria-labelledby="hero-title">
          <div className="hero-grid">
            <div className="hero-copy">
              <div>
                <div className="hero-label">{HERO_LABEL}</div>
                <h1 id="hero-title">
                  {HERO_TITLE_LINES[0]}
                  <br />
                  {HERO_TITLE_LINES[1]}
                </h1>
                <p className="hero-description">{HERO_DESCRIPTION}</p>
                <div className="hero-actions">
                  <a className="hero-primary" href="#learn">
                    Bắt đầu học <span aria-hidden="true">↗</span>
                  </a>
                  <a className="hero-secondary" href="#origin">
                    Vì sao có Ajarline? ↗
                  </a>
                </div>
              </div>
              <div className="hero-small">{HERO_SMALL}</div>
            </div>
            <div className="hero-visual" aria-hidden="true">
              <div className="floor-glow" />
              <div className="door-frame">
                <div className="door-recess" />
                <div className="door-leaf" />
                <div className="door-slit" />
              </div>
              <div className="hero-visual-caption">{HERO_CAPTION}</div>
            </div>
          </div>
        </section>

        <section className="section" id="learn" aria-labelledby="learn-title">
          <div className="shell">
            <div className="section-heading">
              <span className="section-index">{LEARN_INDEX}</span>
              <div>
                <h2 id="learn-title">{LEARN_TITLE}</h2>
                <p>{LEARN_TEXT}</p>
              </div>
            </div>
            {routes.length > 0 && (
              <nav aria-label="Các cách bắt đầu học" className="learning-nav">
                <span className="learning-nav-label">Chọn đường đi</span>
                {routes.map((route, index) => (
                  <a key={route.anchor} href={route.anchor}>
                    <span>{twoDigits(index + 1)}</span>
                    <b>{route.label}</b>
                    <i aria-hidden="true">↗</i>
                  </a>
                ))}
              </nav>
            )}
            <FeaturedSeriesBlock shelf={seriesShelf} onRetry={series.retry} />
            <LearningBottom
              standalone={standaloneShelf}
              onRetryStandalone={standalone.retry}
              topics={topicShelf}
              onRetryTopics={topics.retry}
            />
          </div>
        </section>

        <section className="principles-section" aria-label="Nguyên tắc trải nghiệm">
          <div className="shell principles-grid">
            <blockquote className="principles-quote">
              {PRINCIPLES_QUOTE}
              <footer>{PRINCIPLES_SOURCE}</footer>
            </blockquote>
            <div className="principle-list">
              {PRINCIPLES.map((principle) => (
                <div key={principle.name} className="principle">
                  <b>{principle.name}</b>
                  <span>{principle.text}</span>
                </div>
              ))}
            </div>
          </div>
        </section>

        <NewsBlock shelf={newsShelf} onRetry={news.retry} />

        <section className="section" id="origin" aria-labelledby="origin-title">
          <div className="shell origin-layout">
            <div className="origin-visual" aria-hidden="true">
              <span>{ORIGIN_VISUAL}</span>
            </div>
            <div className="origin-copy">
              <span className="section-index">{ORIGIN_INDEX}</span>
              <h2 id="origin-title">{ORIGIN_TITLE}</h2>
              {ORIGIN_TEXT.map((text) => (
                <p key={text}>{text}</p>
              ))}
              <Link className="link-accent" to={ABOUT_PATH}>
                Đọc câu chuyện Ajarline ↗
              </Link>
            </div>
          </div>
        </section>

        <section className="find" id="find" aria-labelledby="find-heading">
          <div className="shell find-grid">
            <div>
              <span className="micro-label">{FIND_INDEX}</span>
              <h2 id="find-heading">{FIND_TITLE}</h2>
              <p>{FIND_TEXT}</p>
            </div>
            <HomeSearch />
          </div>
        </section>
      </div>
    </ReaderPage>
  )
}

/** A compact error in place of a block, with a retry for that block only. */
function BlockError({ text, onRetry }: { text: string; onRetry: () => void }) {
  return <ReaderStateBlock kind="error" compact text={text} onRetry={onRetry} />
}

/** Topic links of one item, as small tags. Each opens its Topic Home. */
function TopicTags({ topics, label }: { topics: PublicTopicRef[]; label: string }) {
  if (topics.length === 0) {
    return null
  }
  return (
    <ul className="tags" aria-label={label}>
      {topics.map((topic) => (
        <li key={topic.id}>
          <Link className="tag" to={topicHomePath(topic.slug)}>
            {topic.name}
          </Link>
        </li>
      ))}
    </ul>
  )
}

/**
 * The first Series in API order, with the Modules inside it. No "đề xuất"
 * label: the place comes from the order, not from an editorial choice.
 */
function FeaturedSeriesBlock({ shelf, onRetry }: { shelf: HomeShelf<SeriesSummary>; onRetry: () => void }) {
  if (shelf.kind === 'hidden') {
    return null
  }
  if (shelf.kind === 'failed') {
    return (
      <div className="series-feature is-state" id="series">
        <BlockError text="Không tải được Series do lỗi kết nối hoặc máy chủ." onRetry={onRetry} />
      </div>
    )
  }
  const [series] = shelf.items
  return (
    <div className="series-feature" id="series">
      <article aria-labelledby="featured-series-title">
        <div className="micro-label">Series · Có cấu trúc</div>
        <h3 id="featured-series-title">{series.title}</h3>
        <p>{series.summary}</p>
        <p className="feature-meta">
          Cập nhật <time dateTime={series.updatedAt}>{formatReaderDate(series.updatedAt)}</time>
        </p>
        <TopicTags topics={series.topics} label={`Chủ đề của ${series.title}`} />
        <div className="feature-links">
          <Link className="link-accent" to={seriesPath(series.slug)}>
            Mở Series ↗
          </Link>
          <Link className="link-accent" to={seriesIndexPath()}>
            Xem tất cả Series ↗
          </Link>
        </div>
      </article>
      <SeriesOutline slug={series.slug} />
    </div>
  )
}

/**
 * Modules of the featured Series. It is an extra; while it loads or when it
 * fails, the feature shows without it and no error.
 */
function SeriesOutline({ slug }: { slug: string }) {
  const { state } = usePublicSeries(slug)
  if (state.status !== 'found') {
    return null
  }
  const { modules } = state.series
  return (
    <aside className="series-outline" aria-label="Các Module trong Series">
      <div className="outline-label">
        <span className="micro-label">Bên trong Series</span>
        <small>{twoDigits(modules.length)} Module</small>
      </div>
      <ol>
        {modules.map((module, index) => (
          <li key={module.id} className="module-line">
            <span>{twoDigits(index + 1)}</span>
            <div>
              <b>{module.title}</b>
            </div>
          </li>
        ))}
      </ol>
    </aside>
  )
}

interface LearningBottomProps {
  standalone: HomeShelf<ArticleSummary>
  onRetryStandalone: () => void
  topics: HomeShelf<PublicTopicRef>
  onRetryTopics: () => void
}

/** The standalone Article and the Topic links, side by side. */
function LearningBottom({ standalone, onRetryStandalone, topics, onRetryTopics }: LearningBottomProps) {
  if (standalone.kind === 'hidden' && topics.kind === 'hidden') {
    return null
  }
  return (
    <div className="learning-bottom">
      {standalone.kind !== 'hidden' && (
        <section id="independent" aria-labelledby="independent-label">
          <div className="label-row">
            <span className="micro-label" id="independent-label">
              Bài viết độc lập
            </span>
            {standalone.kind === 'items' && (
              <Link className="link-accent" to={standaloneIndexPath()}>
                Xem tất cả ↗
              </Link>
            )}
          </div>
          {standalone.kind === 'failed' ? (
            <BlockError text="Không tải được bài viết độc lập do lỗi kết nối hoặc máy chủ." onRetry={onRetryStandalone} />
          ) : (
            <>
              <h4>
                <Link to={articlePath(standalone.items[0].slug)}>{standalone.items[0].title}</Link>
              </h4>
              <p>{standalone.items[0].summary}</p>
              <TopicTags topics={standalone.items[0].topics} label={`Chủ đề của ${standalone.items[0].title}`} />
            </>
          )}
        </section>
      )}
      {topics.kind !== 'hidden' && (
        <section id="topics" aria-labelledby="topics-label">
          <div className="label-row">
            <span className="micro-label" id="topics-label">
              Khám phá theo Topic
            </span>
            <span className="label-links">
              <Link className="link-accent" to={TOPIC_INDEX_PATH}>
                Xem tất cả chủ đề ↗
              </Link>
              <Link className="link-accent" to={SEARCH_PATH}>
                Tìm nội dung ↗
              </Link>
            </span>
          </div>
          {topics.kind === 'failed' ? (
            <BlockError text="Không tải được chủ đề do lỗi kết nối hoặc máy chủ." onRetry={onRetryTopics} />
          ) : (
            <>
              <h4>{TOPICS_TITLE}</h4>
              <p>{TOPICS_TEXT}</p>
              <ul className="topic-links" aria-label="Các chủ đề">
                {topics.items.map((topic) => (
                  <li key={topic.id}>
                    <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
                  </li>
                ))}
              </ul>
            </>
          )}
        </section>
      )}
    </div>
  )
}

/** The newest News, on the light aqua band of the reference page. No source: the list does not carry it. */
function NewsBlock({ shelf, onRetry }: { shelf: HomeShelf<NewsSummary>; onRetry: () => void }) {
  if (shelf.kind === 'hidden') {
    return null
  }
  return (
    <section className="section" id="news" aria-labelledby="news-title">
      <div className="shell">
        <div className="section-heading">
          <span className="section-index">{NEWS_INDEX}</span>
          <div>
            <h2 id="news-title">{NEWS_TITLE}</h2>
            <p>{NEWS_TEXT}</p>
            {shelf.kind === 'items' && (
              <Link className="link-accent news-head-link" to={newsIndexPath()}>
                Xem toàn bộ Tin công nghệ ↗
              </Link>
            )}
          </div>
        </div>
        {shelf.kind === 'failed' ? (
          <BlockError text="Không tải được tin do lỗi kết nối hoặc máy chủ." onRetry={onRetry} />
        ) : (
          <div className="news-preview">
            {shelf.items.map((item) => (
              <NewsTile key={item.id} news={item} />
            ))}
          </div>
        )}
      </div>
    </section>
  )
}

function NewsTile({ news }: { news: NewsSummary }): ReactNode {
  return (
    <article className="news-tile" aria-labelledby={`news-tile-${news.id}`}>
      <div>
        <div className="news-top">
          <span>{news.topics.map((topic) => topic.name).join(' / ')}</span>
          <time dateTime={news.publishedAt}>{formatReaderShortDate(news.publishedAt)}</time>
        </div>
        <h3 id={`news-tile-${news.id}`}>{news.title}</h3>
        <p>{news.summary}</p>
      </div>
      <div className="news-tile-bottom">
        <Link className="link-accent" to={newsPath(news.slug)} aria-label={`Đọc tin: ${news.title}`}>
          Đọc tin ↗
        </Link>
      </div>
    </article>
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
      <input
        type="search"
        name="q"
        aria-label="Từ khóa tìm kiếm"
        placeholder="Ví dụ: Java memory visibility"
        autoComplete="off"
        value={text}
        onChange={(event) => setText(event.target.value)}
      />
      <button type="submit">Tìm kiếm →</button>
      <span className="search-hint">{FIND_HINT}</span>
    </form>
  )
}
