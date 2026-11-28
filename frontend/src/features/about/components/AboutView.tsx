import { useRef, type ReactNode } from 'react'
import { Link } from 'react-router'

import { EDITORIAL_PROFILE } from '../../../shared/content/editorialProfile'
import { illustrations } from '../../../shared/assets/illustrations'
import { seriesIndexPath } from '../../learning-navigation/learningRoutes'
import { newsIndexPath } from '../../news-reading/newsRoutes'
import { useJourneyLine } from '../useJourneyLine'
import { useRevealOnScroll } from '../useRevealOnScroll'

const CHAPTERS = [
  { id: 'cai-ten', time: '22:00', name: 'Cái tên' },
  { id: 'vi-sao', time: '23:00', name: 'Vì sao có nơi này' },
  { id: 'loi-hua', time: '02:00', name: 'Lời hứa' },
  { id: 'nguoi', time: '03:30', name: 'Người bên đèn' },
  { id: 'troi-sang', time: '05:40', name: 'Trời sáng' },
]

const MEANINGS: { name: string; text: string; icon: ReactNode }[] = [
  {
    name: 'Học hỏi',
    text: 'Đèn sáng vì có người đang học: đọc, thử, ghi chép, sai rồi sửa.',
    icon: (
      <>
        <rect x="3" y="3" width="28" height="40" rx="2" fill="#1b3439" />
        <rect x="7" y="7" width="20" height="36" fill="#203f45" />
        <rect x="7" y="41" width="20" height="2" fill="#ffd88a" />
        <rect x="5" y="43" width="24" height="3" rx="1.5" fill="#f2b84b" opacity=".35" />
      </>
    ),
  },
  {
    name: 'Khiêm tốn',
    text: 'Cửa chỉ hé, không mở toang. Ajarline không tự nhận là nơi biết mọi thứ.',
    icon: (
      <>
        <rect x="3" y="3" width="28" height="40" rx="2" fill="#1b3439" />
        <rect x="7" y="7" width="20" height="36" fill="#fff2cf" />
        <path d="M7 7 L22 8.5 L22 42 L7 43Z" fill="#203f45" />
        <rect x="21.6" y="7" width="1.8" height="36" fill="#fffdf8" />
        <rect x="18" y="41" width="9" height="2" fill="#ffd88a" />
      </>
    ),
  },
  {
    name: 'Chia sẻ',
    text: 'Ánh sáng vẫn lọt ra. Điều đã hiểu thì viết lại cho người đi sau.',
    icon: (
      <>
        <rect x="3" y="3" width="28" height="40" rx="2" fill="#1b3439" />
        <rect x="7" y="7" width="20" height="36" fill="#fff2cf" />
        <path d="M7 7 L18 8.5 L18 42 L7 43Z" fill="#203f45" />
        <rect x="17.6" y="7" width="1.8" height="36" fill="#fffdf8" />
        <path d="M18 43 L27 43 L33 46 L12 46Z" fill="#f2b84b" opacity=".7" />
      </>
    ),
  },
]

const VOWS = [
  {
    title: 'Chậm một chút, nhưng đúng.',
    text: 'Thà bài ra chậm hơn, còn hơn đưa cho bạn một điều chưa kiểm chứng như thể đã chắc chắn.',
  },
  {
    title: 'Bạn luôn biết điều này lấy từ đâu.',
    text: 'Thông tin nào kiểm chứng được thì có nguồn đi kèm, để bạn tự lần về tận gốc.',
  },
  {
    title: 'Chưa chắc thì nói là chưa chắc.',
    text: 'Bài ghi rõ điều đó đúng cho phiên bản nào, trong điều kiện nào, thay vì nói như thể đúng ở mọi nơi.',
  },
  {
    title: 'Sai thì sửa.',
    text: 'Kiến thức công nghệ cũ đi nhanh, người viết cũng có lúc nhầm. Khi thấy sai, bài được sửa và ghi ngày cập nhật.',
  },
  {
    title: 'Ý kiến riêng được gọi đúng tên.',
    text: 'Khi người viết kể trải nghiệm hay nêu suy nghĩ của mình, bài nói rõ đó là góc nhìn, tách khỏi phần kiến thức.',
  },
]

const GIFTS = [
  {
    title: 'Không ai đứng mãi ở phía tối.',
    text: 'Người viết ở đây cũng từng đứng ngoài rất nhiều khe cửa: một bài viết, một trang tài liệu, câu trả lời của một người lạ lúc nửa đêm. Hôm nay bạn đọc ở đây; rồi sẽ có lúc bạn hé cửa của mình. Ánh sáng đi qua nhiều căn phòng, không thuộc về ai.',
  },
  {
    title: 'Học và chia sẻ là một vòng.',
    text: 'Viết ra để hiểu kỹ hơn. Một câu hỏi, một lời chỉ chỗ còn sai là ánh sáng đi ngược vào phòng, và người viết học tiếp từ đó.',
  },
  {
    title: 'Bền bỉ trước, nhận lại sau.',
    text: 'Đêm thì dài và lặng lẽ. Điều nhận lại đến sau, không hẹn trước, có khi từ một hướng không ngờ.',
  },
]

const ONWARD = [
  { to: seriesIndexPath(), name: 'Series', hint: 'Đi theo một con đường có thứ tự' },
  { to: '/topics', name: 'Chủ đề', hint: 'Tìm theo ngăn kệ, từng mảng kiến thức' },
  { to: newsIndexPath(), name: 'Tin công nghệ', hint: 'Nhìn ra cửa sổ: điều vừa thay đổi, kèm nguồn' },
  { to: '/search', name: 'Tìm kiếm', hint: 'Hỏi thẳng điều bạn đang muốn hiểu' },
]

/** Two digits for the order of a vow. */
function twoDigits(value: number): string {
  return String(value).padStart(2, '0')
}

/**
 * The About page, where the brand speaks loudest (brand §6) and tells one
 * night: a lit room whose window is not quite shut, from the hour the lamp is
 * lit until dawn, when the light comes back the other way. The hero is one
 * wide night scene with the words in its open middle; a line of light runs
 * down the page through a station per chapter (useJourneyLine). The page is
 * static text, so it has no loading, empty or error state. Blocks fade in as
 * the reader scrolls (useRevealOnScroll). The styles are in AboutPage.css.
 */
export function AboutView() {
  const rootRef = useRef<HTMLElement>(null)
  useRevealOnScroll(rootRef)
  useJourneyLine(rootRef)

  return (
    <article aria-labelledby="about-title" className="reader-about-page" ref={rootRef}>
      <title>Về Ajarline · Ajarline</title>

      <section className="hero">
        <div className="hero-stage">
          <div aria-hidden="true" className="hero-ground" />
          <div aria-hidden="true" className="hero-scene">
            <img alt="" decoding="async" fetchPriority="high" height="640" src={illustrations.aboutHead} width="1800" />
          </div>
          <div className="hero-copy">
            <p className="kicker">Về Ajarline</p>
            <h1 id="about-title">
              Có một căn phòng vẫn sáng đèn, và ô cửa sổ <em>không khép hẳn.</em>
            </h1>
            <p className="lead">
              Bên trong có một người đang học. Ánh đèn lọt qua khe cửa sổ thành một đường mảnh, chạy tới tận đây.
              Ajarline là đường sáng đó: một nơi đọc và học công nghệ bằng tiếng Việt, do một người viết, để ngỏ cho bất
              kỳ ai đi ngang.
            </p>
            <nav className="toc" aria-labelledby="about-toc-title">
              <h2 id="about-toc-title">Một đêm, từ lúc lên đèn tới khi trời sáng</h2>
              <ol>
                {CHAPTERS.map((chapter) => (
                  <li key={chapter.id}>
                    <a href={`#${chapter.id}`}>
                      <span>{chapter.time}</span>
                      {chapter.name}
                    </a>
                  </li>
                ))}
              </ol>
            </nav>
          </div>
        </div>
      </section>

      <div className="journey">
        <span aria-hidden="true" className="journey-track" />
        <span aria-hidden="true" className="journey-lit" />

        <section className="chapter" id="cai-ten" aria-labelledby="about-name-title">
          <div className="shell chapter-grid">
            <ChapterRail />
            <div>
              <ChapterLabel time="22:00" text="Cái tên" />
              <div className="name-grid">
                <div className="name-panel" data-reveal>
                  <h2 className="equation" id="about-name-title">
                    <span className="visually-hidden">Ajar + line.</span>
                    <span aria-hidden="true">
                      <span className="w1">Ajar</span>
                      <span className="slit" />
                      <span className="w2">line.</span>
                    </span>
                  </h2>
                  <dl className="glosses">
                    <div>
                      <dt>Ajar</dt>
                      <dd>hé mở</dd>
                    </div>
                    <div>
                      <dt>line</dt>
                      <dd>một đường, một vệt mảnh</dd>
                    </div>
                  </dl>
                </div>
                <div className="name-side" data-reveal>
                  <div className="prose">
                    <p className="prose-lead">Ghép lại là vệt sáng lọt qua cánh cửa hé giữa đêm.</p>
                    <p>
                      Đó là một ẩn dụ, không phải nghĩa từ điển. Cái tên giữ lại một khoảnh khắc: căn phòng vẫn là chỗ
                      học riêng của một người, nhưng cửa đủ hé để ánh sáng đi ra ngoài.
                    </p>
                  </div>
                  <p className="name-turn">
                    Mà cửa đã hé thì ánh sáng đi được cả hai chiều. Chiều còn lại, để tới lúc trời sáng.
                  </p>
                  <ul aria-label="Ba tầng nghĩa của tên" className="meanings">
                    {MEANINGS.map((meaning) => (
                      <li key={meaning.name}>
                        <svg aria-hidden="true" viewBox="0 0 34 46">
                          {meaning.icon}
                        </svg>
                        <b>{meaning.name}</b>
                        <span>{meaning.text}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              </div>
              <blockquote className="spirit" data-reveal>
                <p>
                  Tri thức không cần ồn ào để có giá trị. Một điều được hiểu kỹ có thể trở thành{' '}
                  <em>điểm bắt đầu cho rất nhiều điều khác.</em>
                </p>
              </blockquote>
            </div>
          </div>
        </section>

        <section className="chapter" id="vi-sao" aria-labelledby="about-why-title">
          <div className="shell chapter-grid">
            <ChapterRail />
            <div>
              <ChapterLabel time="23:00" text="Vì sao có nơi này" />
              <div className="why">
                <h2 className="chapter-title wide" id="about-why-title" data-reveal>
                  Học công nghệ một mình thì dễ lạc giữa quá nhiều thứ đang ồn.
                </h2>
                <div className="why-body" data-reveal>
                  <p className="prose-lead">
                    Mỗi ngày lại có thêm một framework, một bản phát hành, một bài “phải biết”. Đọc mãi vẫn thấy rời
                    rạc, vì cái thiếu thường không phải thêm thông tin, mà là một chỗ ngồi yên để các mảnh nối được với
                    nhau.
                  </p>
                  <p>
                    Ajarline cố làm chỗ ngồi đó. Kiến thức có thứ tự khi nó cần thứ tự, và có bối cảnh để bạn biết cần
                    gì trước, đang ở đâu, nên đi tiếp hướng nào.
                  </p>
                </div>
              </div>
            </div>
          </div>
        </section>

        <section className="chapter" id="loi-hua" aria-labelledby="about-trust-title">
          <div className="shell chapter-grid">
            <ChapterRail />
            <div>
              <ChapterLabel time="02:00" text="Lời hứa" />
              <div className="split">
                <div className="vows-head" data-reveal>
                  <h2 className="chapter-title" id="about-trust-title">
                    Ánh sáng lọt ra phải là ánh sáng thật.
                  </h2>
                  <p>
                    Bạn không nhìn thấy căn phòng, chỉ thấy vệt sáng lọt ra: những gì được viết ở đây. Nên đây là những
                    điều Ajarline hứa với bạn về chúng, và bạn tự kiểm lại được trong từng bài.
                  </p>
                </div>
                <ol className="vows" aria-label="Năm lời hứa" data-reveal>
                  {VOWS.map((vow, index) => (
                    <li key={vow.title}>
                      <span aria-hidden="true" className="n">
                        {twoDigits(index + 1)}
                      </span>
                      <div>
                        <h3>{vow.title}</h3>
                        <p>{vow.text}</p>
                      </div>
                    </li>
                  ))}
                </ol>
              </div>
            </div>
          </div>
        </section>

        <section className="chapter" id="nguoi" aria-labelledby="about-human-title">
          <div className="shell chapter-grid">
            <ChapterRail />
            <div>
              <ChapterLabel time="03:30" text="Người bên đèn" />
              <div className="split">
                <figure className="person-fig" data-reveal>
                  <div className="frame">
                    <img alt="" decoding="async" height="520" loading="lazy" src={illustrations.aboutWindowAjar} width="720" />
                  </div>
                  <figcaption>Ô cửa sổ hé vừa đủ: một người, một chiếc laptop, ngọn đèn chưa tắt.</figcaption>
                </figure>
                <div className="person-copy" data-reveal>
                  <h2 className="chapter-title" id="about-human-title">
                    Phía sau là một người, không phải một tổ chức.
                  </h2>
                  <div className="prose">
                    <p>
                      Ajarline do một người viết, biên tập và chăm sóc. Vì vậy nội dung ra chậm hơn và phạm vi hẹp hơn
                      một tòa soạn. Đổi lại, mọi bài đi qua cùng một tiêu chuẩn, và luôn có một người đứng tên chịu
                      trách nhiệm.
                    </p>
                    <p>
                      Người viết chỉ xuất hiện khi cần đứng tên cho nội dung, hoặc khi kể một trải nghiệm thật. Phần
                      còn lại, trang sách là chính.
                    </p>
                  </div>
                  {/* The profile is read from the one shared source, never typed again here. */}
                  <div className="sig">
                    <span className="label">{EDITORIAL_PROFILE.responsibilityLabel}</span>
                    <b className="name">{EDITORIAL_PROFILE.displayName}</b>
                    <p className="bio">{EDITORIAL_PROFILE.shortBio}</p>
                    <p className="note">Cái tên này cũng đứng dưới mỗi bài viết và mỗi tin.</p>
                  </div>
                </div>
              </div>
            </div>
          </div>
        </section>

        <section className="chapter chapter-dawn" id="troi-sang" aria-labelledby="about-turn-title">
          <div className="shell chapter-grid">
            <div aria-hidden="true" className="chapter-rail">
              <span className="station journey-end" />
              <span className="return-track" />
              <span className="return-lit" />
              <span className="return-sun" />
            </div>
            <div>
              <ChapterLabel time="05:40" text="Trời sáng" />
              <div className="turn">
                <figure className="turn-fig" data-reveal>
                  <div className="frame">
                    <img alt="" decoding="async" height="400" loading="lazy" src={illustrations.aboutDawn} width="640" />
                  </div>
                  <figcaption>Cùng một khe cửa. Lần này ánh sáng đi vào.</figcaption>
                </figure>
                <div className="turn-copy" data-reveal>
                  <h2 className="chapter-title" id="about-turn-title">
                    Rồi trời sáng, và ánh sáng <span>đi theo chiều ngược lại.</span>
                  </h2>
                  <div className="prose">
                    <p>
                      Cả đêm, ánh đèn lọt ra ngoài qua khe cửa. Sáng nay, nắng lọt vào qua chính khe cửa ấy, rơi xuống
                      sàn của căn phòng vừa tắt đèn.
                    </p>
                    <p>Cửa hé thì ánh sáng đi được cả hai chiều. Đóng hẳn thì không chiều nào.</p>
                  </div>
                </div>
              </div>

              <div className="gifts" data-reveal>
                <h3>Điều căn phòng học được sau một đêm</h3>
                <ol>
                  {GIFTS.map((gift) => (
                    <li key={gift.title}>
                      <h4>{gift.title}</h4>
                      <p>{gift.text}</p>
                    </li>
                  ))}
                </ol>
              </div>

              <div className="closing">
                <div className="closing-copy" data-reveal>
                  <h2 id="about-closing-title">
                    Cửa vẫn hé, <span>dù sáng nay có nắng hay không.</span>
                  </h2>
                  <div className="prose">
                    <p>
                      Đèn có thể tắt, nhưng những gì đã viết ra thì ở lại. Nếu đi ngang và thấy có ích, cứ vào đọc, rồi
                      đi tiếp theo hướng của bạn.
                    </p>
                  </div>
                  <p className="fine">Bạn không nợ gì khi đọc ở đây. Ánh sáng không được cho đi để đòi lại.</p>
                </div>
                <nav aria-labelledby="about-onward-title" className="onward" data-reveal>
                  <h3 id="about-onward-title">Đi tiếp</h3>
                  <ul>
                    {ONWARD.map((item) => (
                      <li key={item.to}>
                        <Link to={item.to}>
                          <b>{item.name}</b>
                          <small>{item.hint}</small>
                          <svg aria-hidden="true" fill="none" height="18" viewBox="0 0 16 16" width="18">
                            <path
                              d="M3 8h10M9 4l4 4-4 4"
                              stroke="currentColor"
                              strokeLinecap="round"
                              strokeLinejoin="round"
                              strokeWidth="1.7"
                            />
                          </svg>
                        </Link>
                      </li>
                    ))}
                  </ul>
                  <Link className="home-link" to="/">
                    hoặc quay về Trang chủ
                  </Link>
                </nav>
              </div>
            </div>
          </div>
        </section>
      </div>
    </article>
  )
}

/** The rail of a chapter: a station on the line of light. */
function ChapterRail() {
  return (
    <div aria-hidden="true" className="chapter-rail">
      <span className="station" />
    </div>
  )
}

/** The mark of a chapter: the hour of the night and its name. */
function ChapterLabel({ time, text }: { time: string; text: string }) {
  return (
    <p className="chapter-label">
      <span className="num">{time}</span>
      {text}
    </p>
  )
}
