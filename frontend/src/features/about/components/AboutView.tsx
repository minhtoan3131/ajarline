import { useRef } from 'react'
import { Link } from 'react-router'

import { EDITORIAL_PROFILE } from '../../../shared/content/editorialProfile'
import { seriesIndexPath } from '../../learning-navigation/learningRoutes'
import { newsIndexPath } from '../../news-reading/newsRoutes'
import { useRevealOnScroll } from '../useRevealOnScroll'

const CONTENT_WAYS = [
  {
    title: 'Học liệu có cấu trúc khi chủ đề cần một đường đi.',
    text: 'Series và Module được dùng khi kiến thức có thứ tự hoặc phụ thuộc. Mục tiêu không phải biến mọi thứ thành khóa học, mà giúp người đọc biết mình đang ở đâu và có thể học gì tiếp theo.',
  },
  {
    title: 'Bài độc lập khi một vấn đề có thể tự đứng vững.',
    text: 'Một bài không cần bị ép vào lộ trình chỉ để hệ thống trông đầy đặn. Nếu câu hỏi đủ khép kín, nó có thể được đọc trực tiếp theo nhu cầu.',
  },
  {
    title: 'Tin được chọn vì đáng hiểu, không vì đang ồn.',
    text: 'Tin công nghệ ưu tiên thay đổi có liên quan tới việc học và vận hành thực tế, luôn cố gắng chỉ đường về nguồn gốc để người đọc tự kiểm chứng.',
  },
  {
    title: 'Góc nhìn được nói đúng là góc nhìn.',
    text: 'Kinh nghiệm và nhận định cá nhân có thể xuất hiện, nhưng không được hòa lẫn với dữ kiện hay tạo cảm giác đó là kết luận khách quan.',
  },
]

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

/** Two digits, the way the reference page numbers its rows. */
function rowNumber(index: number): string {
  return String(index + 1).padStart(2, '0')
}

/**
 * The About page. It is static text: it never loads data, so it has no
 * loading, empty or error state. Class names follow the reference page; the
 * styles are in AboutPage.css. Blocks fade in as the reader scrolls.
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
            <span className="eyebrow">Về Ajarline</span>
            <h1 className="display" id="about-title">
              Một khoảng học riêng tư, nhưng <em>không đóng kín.</em>
            </h1>
            <p className="opening-lead">
              Ajarline là một không gian độc lập để đọc, học và chia sẻ tri thức công nghệ bằng tiếng Việt — nơi việc
              hiểu một điều được đặt cao hơn việc chạy theo mọi thứ đang xảy ra.
            </p>
            <div className="opening-note">
              <i aria-hidden="true" />
              <span>Học kỹ hơn · chia sẻ rõ hơn · đi tiếp khi đã hiểu</span>
            </div>
          </div>
          <div aria-hidden="true" className="door-scene" data-reveal>
            <div className="door-glow" />
            <div className="door-frame">
              <div className="door-panel" />
              <div className="light-slit" />
              <div className="floor-light" />
              <div className="door-caption">
                <b>ajar</b>
                <span>hé mở</span>
                <b>line</b>
                <span>một vệt mảnh</span>
              </div>
              <div className="vertical-note">quiet learning · thoughtful sharing</div>
            </div>
          </div>
        </div>
      </section>

      <section aria-label="Tinh thần" className="bridge">
        <div className="shell bridge-inner">
          <div className="bridge-index">01 / tinh thần</div>
          <blockquote data-reveal>
            Tri thức không cần ồn ào để có giá trị. Một điều được hiểu kỹ có thể trở thành{' '}
            <em>điểm bắt đầu cho rất nhiều điều khác.</em>
          </blockquote>
        </div>
      </section>

      <section aria-labelledby="about-why-title" className="section why">
        <div className="shell why-grid">
          <div className="why-sticky" data-reveal>
            <span className="eyebrow">02 / vì sao tồn tại</span>
            <h2 className="display" id="about-why-title">
              Học công nghệ không nhất thiết phải giống theo dõi một feed.
            </h2>
          </div>
          <div className="why-copy" data-reveal>
            <p className="big-intro">
              Có những lúc điều người học cần không phải thêm một bài viết, mà là một cách sắp xếp giúp những gì đang
              đọc bắt đầu có quan hệ với nhau.
            </p>
            <p>
              Ajarline ưu tiên học liệu và kiến thức được biên soạn có hệ thống. Nội dung cố gắng đặt khái niệm vào đúng
              bối cảnh: cần biết gì trước, đang giải quyết phần nào, và nên tiếp tục ở đâu.
            </p>
            <p>
              Tin công nghệ có thể hữu ích, nhưng không cần biến thành một dòng cập nhật vô tận. Góc nhìn cá nhân có thể
              có giá trị, nhưng không nên lấn át phần kiến thức mà người đọc đến để tìm.
            </p>
            <p>
              Vì vậy Ajarline được xây như một nơi có thể ghé vào để hiểu, tra cứu và học theo nhịp của mình — không có
              áp lực phải theo kịp một lịch xuất bản hay một chuỗi hoàn thành.
            </p>
            <div className="editorial-rule">
              <span>Ưu tiên</span>
              <b>Giá trị học tập → sự tập trung → chất lượng và tính minh bạch → khả năng duy trì lâu dài.</b>
            </div>
          </div>
        </div>
      </section>

      <section aria-labelledby="about-name-title" className="section name-story">
        <div className="shell name-layout">
          <div aria-hidden="true" className="name-visual" data-reveal>
            <div className="name-door" />
            <div className="name-ray" />
            <div className="name-code">
              ajar / slightly open
              <br />
              line / a thin mark
            </div>
          </div>
          <div className="name-copy" data-reveal>
            <span className="eyebrow">03 / tên gọi</span>
            <h2 className="display" id="about-name-title">
              Ajar + line.
            </h2>
            <p>
              Tên Ajarline được gợi từ hai hình ảnh: một cánh cửa hé mở và một đường, một vệt mảnh. Từ đó xuất hiện
              hình ảnh một vệt sáng nhỏ lọt qua cánh cửa giữa đêm.
            </p>
            <p>
              Đây là ẩn dụ thương hiệu, không phải nghĩa từ điển của một từ ghép. Điều quan trọng không nằm ở bóng tối
              hay ánh sáng riêng lẻ, mà ở mối quan hệ giữa một không gian học hỏi riêng tư và sự sẵn lòng chia sẻ tri
              thức ra bên ngoài.
            </p>
            <div className="meanings">
              <div className="meaning">
                <b>Học hỏi</b>
                <span>Tri thức được tìm hiểu, thử, ghi chép và tích lũy bền bỉ.</span>
              </div>
              <div className="meaning">
                <b>Khiêm tốn</b>
                <span>Không tự xem mình là nguồn hiểu biết toàn diện hay người có câu trả lời cho mọi thứ.</span>
              </div>
              <div className="meaning">
                <b>Chia sẻ</b>
                <span>Những điều đã hiểu được đưa ra ngoài theo cách tự nhiên, cẩn thận và có trách nhiệm.</span>
              </div>
            </div>
          </div>
        </div>
      </section>

      <section aria-labelledby="about-content-title" className="section content-philosophy">
        <div className="shell">
          <div className="philosophy-head">
            <span className="eyebrow">04 / cách làm nội dung</span>
            <h2 className="display" data-reveal id="about-content-title">
              Không phải mọi nội dung đều cần được tổ chức theo cùng một cách.
            </h2>
          </div>
          <div className="philosophy-flow">
            {CONTENT_WAYS.map((row, index) => (
              <div className="philosophy-row" data-reveal key={row.title}>
                <span className="n">{rowNumber(index)}</span>
                <h3>{row.title}</h3>
                <p>{row.text}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      <section aria-labelledby="about-trust-title" className="section trust">
        <div className="shell">
          <div className="trust-head">
            <span className="eyebrow">05 / trách nhiệm</span>
            <h2 className="display" data-reveal id="about-trust-title">
              Niềm tin không đến từ việc tự nói mình đáng tin.
            </h2>
          </div>
          <div className="trust-lines">
            {TRUST_LINES.map((line, index) => (
              <div className="trust-line" data-reveal key={line.title}>
                <span className="n">{rowNumber(index)}</span>
                <h3>{line.title}</h3>
                <p>{line.text}</p>
              </div>
            ))}
          </div>
        </div>
      </section>

      <section aria-labelledby="about-human-title" className="section human">
        <div className="shell human-grid">
          <div aria-hidden="true" className="human-mark" data-reveal>
            <div className="human-caption">independent · one-person operated · content first</div>
          </div>
          <div className="human-copy" data-reveal>
            <span className="eyebrow">06 / con người phía sau</span>
            <h2 className="display" id="about-human-title">
              Độc lập, nhỏ gọn và không giả vờ là một tổ chức lớn.
            </h2>
            <p>
              Ajarline được xây dựng và chăm sóc chủ yếu bởi một người. Điều đó đặt ra giới hạn về tốc độ và phạm vi,
              nhưng cũng cho phép sản phẩm giữ một tiêu chuẩn nhất quán về nội dung, giọng điệu và cách ra quyết định.
            </p>
            <p>
              Người viết có thể xuất hiện khi cần chịu trách nhiệm cho nội dung hoặc chia sẻ trải nghiệm. Nhưng Ajarline
              không được tổ chức để biến tác giả thành trung tâm; người đọc đến trước hết để hiểu một điều gì đó.
            </p>
            {/* The profile is read from the one shared source, never typed again here. */}
            <div className="human-name">
              <span>{EDITORIAL_PROFILE.responsibilityLabel}</span>
              <b>{EDITORIAL_PROFILE.displayName}</b>
              <small>{EDITORIAL_PROFILE.shortBio}</small>
            </div>
          </div>
        </div>
      </section>

      <section aria-labelledby="about-closing-title" className="closing">
        <div className="shell closing-inner" data-reveal>
          <span className="eyebrow">07 / hé mở</span>
          <h2 className="display" id="about-closing-title">
            Học trong một khoảng riêng. Chia sẻ khi đã hiểu.
          </h2>
          <p>
            Ajarline không cần trở thành nơi có mọi thứ. Chỉ cần mỗi nội dung được đặt đúng chỗ, đủ rõ để người đọc có
            thể hiểu hơn một chút và biết mình muốn đi tiếp theo hướng nào.
          </p>
          <nav aria-label="Đi tiếp" className="closing-links">
            <Link className="closing-link primary" to={seriesIndexPath()}>
              Mở Học <span aria-hidden="true">→</span>
            </Link>
            <Link className="closing-link" to={newsIndexPath()}>
              Xem Tin công nghệ <span aria-hidden="true">→</span>
            </Link>
          </nav>
        </div>
      </section>
    </article>
  )
}
