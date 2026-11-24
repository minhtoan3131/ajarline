import { useRef } from 'react'
import { Link } from 'react-router'

import { EDITORIAL_PROFILE } from '../../../shared/content/editorialProfile'
import { standaloneIndexPath } from '../../article-browsing/articleRoutes'
import { seriesIndexPath } from '../../learning-navigation/learningRoutes'
import { newsIndexPath } from '../../news-reading/newsRoutes'
import { useRevealOnScroll } from '../useRevealOnScroll'

interface ContentWay {
  kind: string
  title: string
  text: string
  link?: { to: string; label: string }
}

const CONTENT_WAYS: ContentWay[] = [
  {
    kind: 'Series và Module',
    title: 'Học liệu có cấu trúc khi chủ đề cần một đường đi.',
    text: 'Series và Module được dùng khi kiến thức có thứ tự hoặc phụ thuộc. Mục tiêu không phải biến mọi thứ thành khóa học, mà giúp người đọc biết mình đang ở đâu và có thể học gì tiếp theo.',
    link: { to: seriesIndexPath(), label: 'Xem các Series' },
  },
  {
    kind: 'Bài viết độc lập',
    title: 'Bài độc lập khi một vấn đề có thể tự đứng vững.',
    text: 'Một bài không cần bị ép vào lộ trình chỉ để hệ thống trông đầy đặn. Nếu câu hỏi đủ khép kín, nó có thể được đọc trực tiếp theo nhu cầu.',
    link: { to: standaloneIndexPath(), label: 'Xem các bài độc lập' },
  },
  {
    kind: 'Tin công nghệ',
    title: 'Tin được chọn vì đáng hiểu, không vì đang ồn.',
    text: 'Tin công nghệ ưu tiên thay đổi có liên quan tới việc học và vận hành thực tế, luôn cố gắng chỉ đường về nguồn gốc để người đọc tự kiểm chứng.',
    link: { to: newsIndexPath(), label: 'Xem tin công nghệ' },
  },
  {
    kind: 'Góc nhìn',
    title: 'Góc nhìn được nói đúng là góc nhìn.',
    text: 'Kinh nghiệm và nhận định cá nhân có thể xuất hiện, nhưng không được hòa lẫn với dữ kiện hay tạo cảm giác đó là kết luận khách quan.',
  },
]

const PRIORITIES = ['Giá trị học tập', 'Sự tập trung', 'Chất lượng và tính minh bạch', 'Khả năng duy trì lâu dài']

const TRUST_LINES = [
  {
    title: 'Đúng trước khi nhanh.',
    text: 'Không cần chạy theo tốc độ nếu đổi lại là mất bối cảnh hoặc biến điều chưa kiểm chứng thành kết luận.',
  },
  {
    title: 'Nguồn phải nhìn thấy được.',
    text: 'Với thông tin có thể kiểm chứng, Ajarline cố gắng chỉ rõ nguồn và tách nguồn gốc khỏi phần tóm tắt hay lý giải của người viết.',
  },
  {
    title: 'Biết nói về giới hạn.',
    text: 'Phiên bản, điều kiện áp dụng, mức độ chắc chắn hoặc phạm vi trải nghiệm cần được nói rõ thay vì bị che dưới một giọng điệu chắc chắn quá mức.',
  },
  {
    title: 'Sửa khi phát hiện sai.',
    text: 'Nội dung kỹ thuật có thể cũ đi hoặc có lỗi. Việc sửa và làm rõ quan trọng hơn việc giữ vẻ ngoài rằng mọi thứ luôn đúng ngay từ đầu.',
  },
]

/** Two digits for the order of a chapter, a principle or a priority. */
function twoDigits(value: number): string {
  return String(value).padStart(2, '0')
}

/**
 * The About page, the one place where the brand speaks loudest (brand §6:
 * "Rõ hơn"). It reads as one walk from night to day: the opening and the name
 * sit in the dark room, the page then opens onto paper, the way a private
 * study is shared outside. A thin amber line runs down the left of every
 * chapter and marks each one, the "line" of the name; the only picture is a
 * geometric gap of light in the opening, drawn once. It is static text: no
 * data, so no loading, empty or error state. Blocks fade in as the reader
 * scrolls. The styles are in AboutPage.css.
 */
export function AboutView() {
  const rootRef = useRef<HTMLElement>(null)
  useRevealOnScroll(rootRef)

  return (
    <article aria-labelledby="about-title" className="reader-about-page" ref={rootRef}>
      <title>Về Ajarline · Ajarline</title>

      <section className="opening">
        <div className="shell opening-grid">
          <div className="opening-copy" data-reveal>
            <p className="opening-label">Về Ajarline</p>
            <h1 id="about-title">
              Một khoảng học riêng tư, nhưng <em>không đóng kín.</em>
            </h1>
            <p className="opening-lead">
              Ajarline là một không gian độc lập để đọc, học và chia sẻ tri thức công nghệ bằng tiếng Việt, nơi việc
              hiểu một điều được đặt cao hơn việc chạy theo mọi thứ đang xảy ra.
            </p>
          </div>
          {/* Two panels and the gap between them: a door left ajar, drawn as geometry only. */}
          <div aria-hidden="true" className="gap-of-light">
            <span className="panel panel-left" />
            <span className="slit" />
            <span className="panel panel-right" />
            <span className="spill" />
          </div>
        </div>
      </section>

      <section aria-labelledby="about-name-title" className="chapter chapter-night name">
        <div className="shell chapter-body">
          <ChapterLabel number={1} text="Tên gọi" />
          <h2 className="name-equation" id="about-name-title" data-reveal>
            <span className="word">Ajar</span> <span className="plus">+</span>{' '}
            <span className="word word-line">line</span>
            <span className="visually-hidden">.</span>
          </h2>
          <dl className="glosses" data-reveal>
            <div>
              <dt>Ajar</dt>
              <dd>hé mở</dd>
            </div>
            <div>
              <dt>line</dt>
              <dd>một đường, một vệt mảnh</dd>
            </div>
          </dl>
          <div className="name-copy" data-reveal>
            <p>
              Từ hai hình ảnh đó xuất hiện một vệt sáng nhỏ lọt qua cánh cửa hé giữa đêm. Đây là ẩn dụ thương hiệu, không
              phải nghĩa từ điển của một từ ghép.
            </p>
            <p>
              Điều quan trọng không nằm ở bóng tối hay ánh sáng riêng lẻ, mà ở mối quan hệ giữa một không gian học hỏi
              riêng tư và sự sẵn lòng chia sẻ tri thức ra bên ngoài.
            </p>
          </div>
          <ul aria-label="Ba tầng nghĩa của tên" className="meanings" data-reveal>
            <li>
              <b>Học hỏi</b>
              <span>Tri thức được tìm hiểu, thử, ghi chép và tích lũy bền bỉ.</span>
            </li>
            <li>
              <b>Khiêm tốn</b>
              <span>Không tự xem mình là nguồn hiểu biết toàn diện hay người có câu trả lời cho mọi thứ.</span>
            </li>
            <li>
              <b>Chia sẻ</b>
              <span>Những điều đã hiểu được đưa ra ngoài theo cách tự nhiên, cẩn thận và có trách nhiệm.</span>
            </li>
          </ul>
          <blockquote className="spirit" data-reveal>
            <p>
              Tri thức không cần ồn ào để có giá trị. Một điều được hiểu kỹ có thể trở thành{' '}
              <em>điểm bắt đầu cho rất nhiều điều khác.</em>
            </p>
          </blockquote>
        </div>
      </section>

      <section aria-labelledby="about-why-title" className="chapter why">
        <div className="shell chapter-body">
          <ChapterLabel number={2} text="Vì sao tồn tại" />
          <div className="split">
            <h2 className="chapter-title" id="about-why-title" data-reveal>
              Học công nghệ không nhất thiết phải giống theo dõi một feed.
            </h2>
            <div className="prose" data-reveal>
              <p className="prose-lead">
                Có những lúc điều người học cần không phải thêm một bài viết, mà là một cách sắp xếp giúp những gì đang
                đọc bắt đầu có quan hệ với nhau.
              </p>
              <p>
                Ajarline ưu tiên học liệu và kiến thức được biên soạn có hệ thống. Nội dung cố gắng đặt khái niệm vào
                đúng bối cảnh: cần biết gì trước, đang giải quyết phần nào, và nên tiếp tục ở đâu.
              </p>
              <p>
                Tin công nghệ có thể hữu ích, nhưng không cần biến thành một dòng cập nhật vô tận. Góc nhìn cá nhân có
                thể có giá trị, nhưng không nên lấn át phần kiến thức mà người đọc đến để tìm.
              </p>
              <p>
                Vì vậy Ajarline được xây như một nơi có thể ghé vào để hiểu, tra cứu và học theo nhịp của mình, không có
                áp lực phải theo kịp một lịch xuất bản hay một chuỗi hoàn thành.
              </p>
            </div>
          </div>
          <div className="priorities" data-reveal>
            <h3>Khi phải chọn, Ajarline ưu tiên theo thứ tự này</h3>
            <ol>
              {PRIORITIES.map((priority, index) => (
                <li key={priority}>
                  <span aria-hidden="true" className="step">
                    {twoDigits(index + 1)}
                  </span>
                  <span>{priority}</span>
                </li>
              ))}
            </ol>
          </div>
        </div>
      </section>

      <section aria-labelledby="about-content-title" className="chapter ways">
        <div className="shell chapter-body">
          <ChapterLabel number={3} text="Cách làm nội dung" />
          <h2 className="chapter-title wide" id="about-content-title" data-reveal>
            Không phải mọi nội dung đều cần được tổ chức theo cùng một cách.
          </h2>
          <ul aria-label="Bốn cách tổ chức nội dung" className="way-grid">
            {CONTENT_WAYS.map((way) => (
              <li className="way" data-reveal key={way.kind}>
                <p className="way-kind">{way.kind}</p>
                <h3>{way.title}</h3>
                <p>{way.text}</p>
                {way.link && (
                  <Link className="way-link" to={way.link.to}>
                    {way.link.label}
                  </Link>
                )}
              </li>
            ))}
          </ul>
        </div>
      </section>

      <section aria-labelledby="about-trust-title" className="chapter trust">
        <div className="shell chapter-body">
          <ChapterLabel number={4} text="Trách nhiệm" />
          <h2 className="chapter-title wide" id="about-trust-title" data-reveal>
            Niềm tin không đến từ việc tự nói mình đáng tin.
          </h2>
          <ol aria-label="Bốn cam kết" className="trust-lines">
            {TRUST_LINES.map((line, index) => (
              <li className="trust-line" data-reveal key={line.title}>
                <span aria-hidden="true" className="trust-number">
                  {twoDigits(index + 1)}
                </span>
                <h3>{line.title}</h3>
                <p>{line.text}</p>
              </li>
            ))}
          </ol>
        </div>
      </section>

      <section aria-labelledby="about-human-title" className="chapter human">
        <div className="shell chapter-body">
          <ChapterLabel number={5} text="Người phía sau" />
          <div className="split">
            <h2 className="chapter-title" id="about-human-title" data-reveal>
              Độc lập, nhỏ gọn và không giả vờ là một tổ chức lớn.
            </h2>
            <div className="prose" data-reveal>
              <p>
                Ajarline được xây dựng và chăm sóc chủ yếu bởi một người. Điều đó đặt ra giới hạn về tốc độ và phạm vi,
                nhưng cũng cho phép sản phẩm giữ một tiêu chuẩn nhất quán về nội dung, giọng điệu và cách ra quyết định.
              </p>
              <p>
                Người viết có thể xuất hiện khi cần chịu trách nhiệm cho nội dung hoặc chia sẻ trải nghiệm. Nhưng
                Ajarline không được tổ chức để biến tác giả thành trung tâm; người đọc đến trước hết để hiểu một điều gì
                đó.
              </p>
              {/* The profile is read from the one shared source, never typed again here. */}
              <div className="signature">
                <span>{EDITORIAL_PROFILE.responsibilityLabel}</span>
                <b>{EDITORIAL_PROFILE.displayName}</b>
                <small>{EDITORIAL_PROFILE.shortBio}</small>
              </div>
            </div>
          </div>
        </div>
      </section>

      <section aria-labelledby="about-closing-title" className="chapter closing">
        <div className="shell chapter-body">
          <ChapterLabel number={6} text="Hé mở" />
          <div className="closing-inner" data-reveal>
            <h2 id="about-closing-title">Học trong một khoảng riêng. Chia sẻ khi đã hiểu.</h2>
            <p>
              Ajarline không cần trở thành nơi có mọi thứ. Chỉ cần mỗi nội dung được đặt đúng chỗ, đủ rõ để người đọc
              có thể hiểu hơn một chút và biết mình muốn đi tiếp theo hướng nào.
            </p>
            <nav aria-label="Đi tiếp" className="closing-links">
              <Link className="closing-link primary" to={seriesIndexPath()}>
                Xem các Series
              </Link>
              <Link className="closing-link" to={newsIndexPath()}>
                Đọc tin công nghệ
              </Link>
              <Link className="closing-link" to="/search">
                Tìm kiếm
              </Link>
            </nav>
          </div>
        </div>
      </section>
    </article>
  )
}

/** The mark of a chapter on the amber line: its order and its name. */
function ChapterLabel({ number, text }: { number: number; text: string }) {
  return (
    <p className="chapter-label">
      <span className="chapter-number">{twoDigits(number)}</span>
      {text}
    </p>
  )
}
