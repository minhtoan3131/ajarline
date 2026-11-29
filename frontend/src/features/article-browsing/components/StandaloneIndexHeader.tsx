import { Link } from 'react-router'

import { illustrations } from '../../../shared/assets/illustrations'
import { Breadcrumbs } from '../../../shared/ui/Breadcrumbs'
import { seriesIndexPath } from '../../learning-navigation/learningRoutes'

const STANDALONE_INDEX_LEAD = 'Những bài đọc riêng lẻ. Mỗi bài đứng một mình, không theo trình tự nào.'

/**
 * The reading desk at the top of the standalone Article Index. It needs no
 * data, so it also shows while the page loads or fails.
 */
export function StandaloneIndexHeader() {
  return (
    <section aria-labelledby="standalone-index-title" className="desk-head">
      <div className="shell desk-head-grid">
        <div className="desk-head-words">
          <Breadcrumbs items={[{ label: 'Trang chủ', to: '/' }, { label: 'Bài viết độc lập' }]} />
          <h1 id="standalone-index-title">Bài viết độc lập</h1>
          <p className="lead">{STANDALONE_INDEX_LEAD}</p>
          <section aria-labelledby="standalone-choose-title" className="choose">
            <h2 id="standalone-choose-title">Đọc một bài hay đi một lộ trình?</h2>
            <ul>
              <li className="is-here">
                <img alt="" decoding="async" height="40" src={illustrations.spotArticle} width="40" />
                <span>
                  <b>
                    Bài viết độc lập <span className="here-tag">Bạn đang ở đây</span>
                  </b>
                  <span className="choose-text">một câu hỏi, đọc một lần là trọn; không cần đọc bài nào trước</span>
                </span>
              </li>
              <li>
                <img alt="" decoding="async" height="40" src={illustrations.spotModule} width="40" />
                <span>
                  <b>Series</b>
                  <span className="choose-text">
                    nhiều bài nối thành lộ trình có thứ tự. <Link to={seriesIndexPath()}>Xem các Series</Link>
                  </span>
                </span>
              </li>
            </ul>
          </section>
        </div>
        <figure aria-hidden="true" className="desk-head-scene">
          <img alt="" decoding="async" fetchPriority="high" height="250" src={illustrations.deskLamp} width="520" />
        </figure>
      </div>
    </section>
  )
}
