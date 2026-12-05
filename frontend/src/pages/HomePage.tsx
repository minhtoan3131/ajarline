import '@fontsource/be-vietnam-pro/700.css'
import '@fontsource/be-vietnam-pro/800.css'
import { useRef, useState, type FormEvent, type ReactNode } from 'react'
import { Link, useNavigate } from 'react-router'

import type { ArticleSummary } from '../features/article-browsing/model/articleCollection'
import { standaloneIndexPath } from '../features/article-browsing/articleRoutes'
import { useStandaloneIndex } from '../features/article-browsing/useStandaloneIndex'
import { articlePath } from '../features/article-reading/articleRoutes'
import { useRevealOnScroll } from '../features/about/useRevealOnScroll'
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
import { illustrations } from '../shared/assets/illustrations'
import { formatReaderDate, formatReaderShortDate } from '../shared/lib/formatReaderDate'
import { FallbackCover } from '../shared/ui/FallbackCover'
import { MediaCredit } from '../shared/ui/MediaCredit'
import { MediaImage } from '../shared/ui/MediaImage'
import { TopicPicture } from '../shared/ui/TopicPicture'
import { ReaderPage } from '../shared/ui/ReaderPage'
import { ReaderStateBlock } from '../shared/ui/ReaderStateBlock'
import './HomePage.css'

// Static words of the Home page. Edit them here.
const HERO_TITLE_LINES = ['Hiểu một điều.', 'Rồi đi tiếp từ đó.']
const HERO_TAGLINE = 'Học liệu và tin công nghệ bằng tiếng Việt, giải thích đủ chậm cho người mới.'

/** Items each corner asks for. The server accepts 1 to 50. */
const SERIES_SIZE = 3
const STANDALONE_SIZE = 3
const NEWS_SIZE = 3
/** Topics shown on the shelf; the rest are one click away on the Topic index. */
const TOPIC_LIMIT = 4
const TOPIC_INDEX_PATH = '/topics'
const SEARCH_PATH = '/search'
const ABOUT_PATH = '/about'

const NOT_LIST = [
  'Pop-up chặn ngang lúc đang đọc',
  'Cửa sổ thúc đăng ký hay để lại email',
  'Chuỗi ngày học, huy hiệu, bảng xếp hạng',
  'Dòng tin cuộn mãi không có đáy',
  'Tít giật gân, đếm ngược, “chỉ còn hôm nay”',
  'Lời mời chen vào giữa bài đang đọc',
]

/** What a corner's content shows. Loading and empty both show nothing; the corner's words stay. */
type CornerBlock<T> = { kind: 'hidden' } | { kind: 'failed' } | { kind: 'items'; items: T[] }

function blockOf<T>(status: 'loading' | 'failed' | 'loaded', items: T[]): CornerBlock<T> {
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

function blockOfCollection<T>(state: CollectionState<T>): CornerBlock<T> {
  return state.status === 'found' ? blockOf('loaded', state.collection.items) : blockOf(state.status, [])
}

function blockOfTopics(state: TopicIndexState): CornerBlock<PublicTopicRef> {
  return state.status === 'ready' ? blockOf('loaded', state.topics) : blockOf(state.status, [])
}

function twoDigits(value: number): string {
  return String(value).padStart(2, '0')
}

/**
 * Home is the threshold of the lamplit room (ajarline-kb ux/settled, Home v18).
 * The hero is the night hallway with the door ajar, the words and the search on
 * its empty wall. Past it, on a white page, "where to start" names four
 * corners of the room, each with its own scene and its own kind of content:
 * the path (Series), the desk lamp (standalone Articles), the shelf (Topics)
 * and the window (News, the only place with a photo). Then what readers will
 * not find here, and a door back to the About scene.
 *
 * Each corner loads on its own, so one failed request never hides the others.
 * An empty corner keeps its words and hides its list; a failed one shows an
 * error with its own retry.
 */
export function HomePage() {
  const rootRef = useRef<HTMLDivElement>(null)
  useRevealOnScroll(rootRef)

  const series = useSeriesIndex(0, SERIES_SIZE)
  const standalone = useStandaloneIndex(0, STANDALONE_SIZE)
  const news = useNewsIndex(0, NEWS_SIZE)
  const topics = useTopicIndex()

  return (
    <ReaderPage width="full">
      <title>Ajarline</title>
      <div className="reader-home" ref={rootRef}>
        <section className="hero" aria-labelledby="hero-title">
          <div className="hero-in">
            <div aria-hidden="true" className="hero-ground" />
            <div className="hero-stage">
              <div aria-hidden="true" className="hero-scene">
                <img alt="" decoding="async" fetchPriority="high" height="624" src={illustrations.homeHead} width="1800" />
              </div>
              <div className="hero-copy">
                <h1 id="hero-title">
                  <span className="hero-line">{HERO_TITLE_LINES[0]}</span>{' '}
                  <span className="hero-line">{HERO_TITLE_LINES[1]}</span>
                </h1>
                <p className="hero-tagline">{HERO_TAGLINE}</p>
                <HomeSearch />
              </div>
            </div>
          </div>
        </section>

        <div className="lr">
          <section className="lr-start" aria-labelledby="start-title">
            <div className="lr-shell">
              <header className="lr-head" data-reveal>
                <div>
                  <h2 id="start-title">Bắt đầu từ đâu</h2>
                  <p>
                    Ajarline có bốn góc, mỗi góc một kiểu nội dung và một cách đọc riêng. Chọn góc hợp với điều bạn đang
                    cần.
                  </p>
                </div>
                <nav className="lr-legend" aria-label="Đi tới một góc">
                  <a href="#series"><span className="dot dot--path" />Con đường</a>
                  <a href="#articles"><span className="dot dot--desk" />Bàn đèn</a>
                  <a href="#topics"><span className="dot dot--shelf" />Kệ sách</a>
                  <a href="#news"><span className="dot dot--window" />Ô cửa sổ</a>
                </nav>
              </header>
            </div>
          </section>

          <SeriesCorner block={blockOfCollection(series.state)} onRetry={series.retry} />
          <ArticlesCorner block={blockOfCollection(standalone.state)} onRetry={standalone.retry} />
          <TopicsCorner block={blockOfTopics(topics.state)} onRetry={topics.retry} />
          <NewsCorner block={blockOfCollection(news.state)} onRetry={news.retry} />

          <section className="nots" aria-labelledby="nots-title">
            <div className="lr-shell">
              <div className="nots-grid" data-reveal>
                <div>
                  <h2 id="nots-title">Và những thứ bạn sẽ không gặp ở đây.</h2>
                  <p className="nots-intro">
                    Mọi nội dung đọc tự do, không cần tài khoản. Không có lịch phải theo kịp: ghé vào khi cần, đọc theo
                    nhịp của bạn.
                  </p>
                </div>
                <ul aria-label="Những thứ không có ở Ajarline">
                  {NOT_LIST.map((text) => (
                    <li key={text}>{text}</li>
                  ))}
                </ul>
              </div>
            </div>
          </section>

          <section className="about-band" aria-labelledby="about-title">
            <div className="lr-shell">
              <Link className="about-card" data-reveal to={ABOUT_PATH}>
                <img alt="" decoding="async" height="640" loading="lazy" src={illustrations.aboutHead} width="1800" />
                <span className="about-copy">
                  <span className="eyebrow">Về Ajarline</span>
                  <h2 id="about-title">Vì sao căn phòng này vẫn sáng đèn?</h2>
                  <span className="about-text">Cái tên, lời hứa với người đọc, và người ngồi bên đèn.</span>
                  <span className="go">Đọc câu chuyện Ajarline</span>
                </span>
              </Link>
            </div>
          </section>
        </div>
      </div>
    </ReaderPage>
  )
}

interface CornerProps {
  id: string
  titleId: string
  number: number
  dot: 'path' | 'desk' | 'shelf' | 'window'
  kind: string
  title: string
  text: string
  link: { to: string; label: string }
  figure: { src: string; className: string; width: number; height: number }
  flip?: boolean
  extraClass?: string
  bodyLabel: [string, string]
  children: ReactNode
}

/**
 * One corner of the room: its number on the divider, its words next to its
 * scene (flipped on alternate corners), then the content under a short label.
 * The scene is decoration; the words and the link carry the meaning.
 */
function Corner(props: CornerProps) {
  const { id, titleId, number, dot, kind, title, text, link, figure, flip, extraClass, bodyLabel, children } = props
  const className = ['corner', flip ? 'corner--flip' : '', extraClass ?? ''].filter(Boolean).join(' ')
  return (
    <section id={id} className={className} aria-labelledby={titleId}>
      <div className="lr-shell">
        <span className="corner-mark" aria-hidden="true">
          <span className={`dot dot--${dot}`} />
          {twoDigits(number)}
        </span>
        <div className="corner-top" data-reveal>
          <div className="corner-copy">
            <p className="corner-kind">{kind}</p>
            <h3 id={titleId}>{title}</h3>
            <p>{text}</p>
            <Link className="reader-more" to={link.to}>
              {link.label}
            </Link>
          </div>
          <figure aria-hidden="true" className={`corner-fig ${figure.className}`}>
            <img alt="" decoding="async" height={figure.height} loading="lazy" src={figure.src} width={figure.width} />
          </figure>
        </div>
        {children === null ? null : (
          <div className="corner-body" data-reveal>
            <p className="body-label">
              <span aria-hidden="true" className={`dot dot--${dot}`} />
              <span className="n">{twoDigits(number)}</span>
              <span>{bodyLabel[0]}</span>
              <span aria-hidden="true" className="sep">·</span>
              <b>{bodyLabel[1]}</b>
            </p>
            {children}
          </div>
        )}
      </div>
    </section>
  )
}

/** A compact error in place of a corner's list, with a retry for that corner only. */
function CornerError({ text, onRetry }: { text: string; onRetry: () => void }) {
  return <ReaderStateBlock kind="error" compact text={text} onRetry={onRetry} />
}

interface CornerBlockProps<T> {
  block: CornerBlock<T>
  onRetry: () => void
}

/** Learning in order: every Series the same way, with its Modules as stations on a path. No Series is "featured". */
function SeriesCorner({ block, onRetry }: CornerBlockProps<SeriesSummary>) {
  return (
    <Corner
      id="series"
      titleId="series-way-title"
      number={1}
      dot="path"
      kind="Con đường ra từ cửa · Series và Module"
      title="Khi kiến thức cần thứ tự, nó thành một con đường."
      text="Series là lộ trình, Module là các trạm đèn dọc đường: từ nền tảng tới chỗ bạn tự làm được. Bạn luôn biết mình đang ở trạm nào và trạm kế là gì."
      link={{ to: seriesIndexPath(), label: 'Học theo Series' }}
      figure={{ src: illustrations.pathNight, className: 'corner-fig--night', width: 960, height: 540 }}
      bodyLabel={['Con đường', 'Series đang có']}
    >
      {block.kind === 'hidden' ? null : block.kind === 'failed' ? (
        <CornerError text="Không tải được Series do lỗi kết nối hoặc máy chủ." onRetry={onRetry} />
      ) : (
        <ul className="series-cards" aria-label="Các Series">
          {block.items.map((item) => (
            <SeriesCard key={item.id} series={item} />
          ))}
        </ul>
      )}
    </Corner>
  )
}

/** The Modules are an extra; while they load or when they fail, the card shows without them and no error. */
function SeriesCard({ series }: { series: SeriesSummary }) {
  const { state } = usePublicSeries(series.slug)
  const modules = state.status === 'found' ? state.series.modules : []
  const topic = series.topics[0]

  return (
    <li className="scard">
      <FallbackCover cover={series.cover} topic={topic}>
        {topic !== undefined && (
          <Link className="cover-tag" to={topicHomePath(topic.slug)}>
            {topic.name}
          </Link>
        )}
      </FallbackCover>
      <div className="scard-body">
        <h4>
          <Link to={seriesPath(series.slug)}>{series.title}</Link>
        </h4>
        <p>{series.summary}</p>
        <p className="meta">
          {modules.length > 0 && (
            <>
              <b>{modules.length} Module</b> ·{' '}
            </>
          )}
          Cập nhật <time dateTime={series.updatedAt}>{formatReaderDate(series.updatedAt)}</time>
        </p>
      </div>
      {modules.length > 0 && (
        <ol className="stations" aria-label={`Các Module của ${series.title}`}>
          {modules.map((module, index) => (
            <li key={module.id}>
              <Link to={modulePath(module.slug)}>
                <span aria-hidden="true">{twoDigits(index + 1)}</span>
                {module.title}
              </Link>
            </li>
          ))}
        </ol>
      )}
    </li>
  )
}

function TopicLinks({ topics }: { topics: PublicTopicRef[] }) {
  return (
    <>
      {topics.map((topic) => (
        <Link key={topic.id} to={topicHomePath(topic.slug)}>
          {topic.name}
        </Link>
      ))}
    </>
  )
}

/** One standalone Article, the newest, set large; the others as rows. The list does not carry a date. */
function ArticlesCorner({ block, onRetry }: CornerBlockProps<ArticleSummary>) {
  return (
    <Corner
      id="articles"
      titleId="article-title"
      number={2}
      dot="desk"
      kind="Bàn đèn · Bài viết độc lập"
      title="Khi một câu hỏi tự đứng được, nó chỉ cần một chỗ ngồi."
      text="Một bài trọn vẹn cho một vấn đề, đọc xong là dùng được. Bài không bị ép vào lộ trình chỉ để mọi thứ trông đầy đặn."
      link={{ to: standaloneIndexPath(), label: 'Xem tất cả bài độc lập' }}
      figure={{ src: illustrations.deskLamp, className: 'corner-fig--desk', width: 640, height: 480 }}
      flip
      bodyLabel={['Bàn đèn', 'Bài mới đăng']}
    >
      {block.kind === 'hidden' ? null : block.kind === 'failed' ? (
        <CornerError text="Không tải được bài viết độc lập do lỗi kết nối hoặc máy chủ." onRetry={onRetry} />
      ) : (
        <div className="articles">
          <article className="newest" aria-labelledby="newest-title">
            <p className="flag">Mới nhất</p>
            <h4 id="newest-title">
              <Link to={articlePath(block.items[0].slug)}>{block.items[0].title}</Link>
            </h4>
            <p>{block.items[0].summary}</p>
            {block.items[0].topics.length > 0 && (
              <p className="row-meta">
                <TopicLinks topics={block.items[0].topics} />
              </p>
            )}
          </article>
          {block.items.length > 1 && (
            <ul className="arows" aria-label="Các bài độc lập khác">
              {block.items.slice(1).map((item) => (
                <li key={item.id} className="arow">
                  <h4>
                    <Link to={articlePath(item.slug)}>{item.title}</Link>
                  </h4>
                  <p>{item.summary}</p>
                  {item.topics.length > 0 && (
                    <p className="row-meta">
                      <TopicLinks topics={item.topics} />
                    </p>
                  )}
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </Corner>
  )
}

/** The shelf: a picture per Topic, then a dashed tile to the whole shelf. No colour per Topic, and never a search. */
function TopicsCorner({ block, onRetry }: CornerBlockProps<PublicTopicRef>) {
  return (
    <Corner
      id="topics"
      titleId="topic-title"
      number={3}
      dot="shelf"
      kind="Kệ sách · Chủ đề"
      title="Khi muốn tìm theo mảng, kệ sách đã xếp sẵn."
      text="Mỗi Chủ đề là một ngăn kệ, gom Series, bài viết và tin của cùng một mảng kiến thức vào một chỗ."
      link={{ to: TOPIC_INDEX_PATH, label: 'Xem tất cả chủ đề' }}
      figure={{ src: illustrations.bookshelf, className: 'corner-fig--shelf', width: 520, height: 420 }}
      bodyLabel={['Kệ sách', 'Các chủ đề, xếp theo tên']}
    >
      {block.kind === 'hidden' ? null : block.kind === 'failed' ? (
        <CornerError text="Không tải được chủ đề do lỗi kết nối hoặc máy chủ." onRetry={onRetry} />
      ) : (
        <ul className="topics" aria-label="Các chủ đề">
          {block.items.slice(0, TOPIC_LIMIT).map((topic) => (
            <li key={topic.id} className="topic">
              <span aria-hidden="true" className="topic-pic">
                <TopicPicture height={240} sizes="240px" topic={topic} width={240} />
              </span>
              <h4>
                <Link to={topicHomePath(topic.slug)}>{topic.name}</Link>
              </h4>
            </li>
          ))}
          <li>
            <Link className="topic-all" to={TOPIC_INDEX_PATH}>
              <b>Tất cả chủ đề</b>
              <span>Cả kệ, xếp theo tên, kèm ô tìm tên chủ đề</span>
            </Link>
          </li>
        </ul>
      )}
    </Corner>
  )
}

/**
 * The window: the only place the room looks out at the real world. The list
 * does not carry a photo or a source yet (slices/ROADMAP.md §11), so every item
 * shows the generated picture: the Topic's own scene on the night frame.
 */
function NewsCorner({ block, onRetry }: CornerBlockProps<NewsSummary>) {
  return (
    <Corner
      id="news"
      titleId="news-title"
      number={4}
      dot="window"
      kind="Ô cửa sổ · Tin công nghệ"
      title="Nhìn ra ngoài một chút, rồi quay lại bàn."
      text="Tin được chọn vì đáng hiểu, không vì đang ồn. Mỗi tin là một bản tóm tắt ngắn, chỉ đường về nguồn để bạn tự kiểm chứng."
      link={{ to: newsIndexPath(), label: 'Xem tất cả tin công nghệ' }}
      figure={{ src: illustrations.windowDawn, className: 'corner-fig--window', width: 640, height: 480 }}
      flip
      extraClass="corner--news"
      bodyLabel={['Ô cửa sổ', 'Tin mới đăng']}
    >
      {block.kind === 'hidden' ? null : block.kind === 'failed' ? (
        <CornerError text="Không tải được tin do lỗi kết nối hoặc máy chủ." onRetry={onRetry} />
      ) : (
        <div className="news">
          <NewsStory item={block.items[0]} lead />
          {block.items.length > 1 && (
            <ul className="nrows" aria-label="Các tin mới khác">
              {block.items.slice(1).map((item) => (
                <NewsStory key={item.id} item={item} />
              ))}
            </ul>
          )}
        </div>
      )}
    </Corner>
  )
}

function NewsStory({ item, lead = false }: { item: NewsSummary; lead?: boolean }) {
  const topic = item.topics[0]
  const picture =
    item.cover === null ? (
      <figure aria-hidden="true" className="ph">
        <div className="gen">
          <TopicPicture sizes="240px" topic={topic} />
        </div>
      </figure>
    ) : (
      <figure className="ph">
        <div className="gen gen--photo">
          <MediaImage media={item.cover} sizes="(max-width: 40rem) 100vw, 480px" />
          <MediaCredit credit={item.cover.credit} overlay />
        </div>
      </figure>
    )
  const text = (
    <>
      {item.topics.length > 0 && (
        <ul className="kicker" aria-label="Chủ đề của tin">
          {item.topics.map((t) => (
            <li key={t.id}>
              <Link to={topicHomePath(t.slug)}>{t.name}</Link>
            </li>
          ))}
        </ul>
      )}
      <h4>
        <Link to={newsPath(item.slug)}>{item.title}</Link>
      </h4>
      <p className="sum">{item.summary}</p>
      <p className="news-meta">
        <time dateTime={item.publishedAt}>{formatReaderShortDate(item.publishedAt)}</time>
      </p>
    </>
  )

  if (lead) {
    return (
      <article className="story lead-story">
        {picture}
        {text}
      </article>
    )
  }
  return (
    <li className="story nrow">
      <div>{text}</div>
      {picture}
    </li>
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
      <div className="qbox">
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
      <button type="submit" className="qsubmit">
        <svg aria-hidden="true" fill="none" height="18" viewBox="0 0 20 20" width="18">
          <circle cx="8.5" cy="8.5" r="5.5" stroke="currentColor" strokeWidth="1.8" />
          <path d="M13 13l4 4" stroke="currentColor" strokeLinecap="round" strokeWidth="1.8" />
        </svg>
        <span>Tìm kiếm</span>
      </button>
    </form>
  )
}
