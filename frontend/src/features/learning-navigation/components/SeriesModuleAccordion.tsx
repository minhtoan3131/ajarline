import { useState } from 'react'
import { Link } from 'react-router'

import { articlePath } from '../../article-reading/articleRoutes'
import { modulePath } from '../learningRoutes'
import type { SeriesModuleItem } from '../model/publicSeries'

/** With one Module there is nothing to open all at once. */
const OPEN_ALL_FROM = 2

function twoDigits(value: number): string {
  return String(value).padStart(2, '0')
}

interface SeriesModuleAccordionProps {
  modules: SeriesModuleItem[]
  /** "02 Module", as the page intro writes it. */
  moduleCount: string
}

/**
 * The "Lộ trình Module" section of Series Home. The first Module starts open.
 * The Module title is a link to Module Home; only the chevron button opens
 * and closes the Article list, so the two controls never overlap.
 * Class names follow the reference page; the styles are in SeriesPage.css.
 */
export function SeriesModuleAccordion({ modules, moduleCount }: SeriesModuleAccordionProps) {
  const [openIds, setOpenIds] = useState<ReadonlySet<string>>(
    () => new Set(modules.slice(0, 1).map((item) => item.id)),
  )
  const allOpen = openIds.size === modules.length

  function toggle(id: string) {
    setOpenIds((current) => {
      // A new Set each time, so React sees the change.
      const next = new Set(current)
      if (!next.delete(id)) {
        next.add(id)
      }
      return next
    })
  }

  function setAll(open: boolean) {
    setOpenIds(open ? new Set(modules.map((item) => item.id)) : new Set())
  }

  return (
    <section aria-labelledby="modules-title" className="curriculum" id="modules">
      <div className="curriculum-head">
        <div>
          <div className="section-label">01 / Nội dung học</div>
          <h2 id="modules-title">Lộ trình Module</h2>
          <p>
            Mở một Module để xem nhanh các bài viết. Chọn “Mở Module” nếu bạn muốn đọc mục tiêu và ngữ cảnh riêng
            của phần học đó.
          </p>
        </div>
        {modules.length >= OPEN_ALL_FROM && (
          <button type="button" className="expand-all" onClick={() => setAll(!allOpen)}>
            <span aria-hidden="true" className="icon">
              ⌄
            </span>
            <span>{allOpen ? 'Thu gọn tất cả' : 'Mở tất cả'}</span>
          </button>
        )}
      </div>
      <ol className="modules" aria-label="Danh sách Module theo thứ tự">
        {modules.map((item) => (
          <ModuleRow key={item.id} item={item} open={openIds.has(item.id)} onToggle={() => toggle(item.id)} />
        ))}
      </ol>
      <div className="modules-footer">
        <span>
          <strong>{moduleCount}</strong> · Mở bất kỳ Module nào để xem các bài bên trong.
        </span>
        <span>Trình tự được đề xuất, không phải tiến độ bắt buộc.</span>
      </div>
    </section>
  )
}

function ModuleRow({ item, open, onToggle }: { item: SeriesModuleItem; open: boolean; onToggle: () => void }) {
  const panelId = `module-panel-${item.id}`
  const rank = twoDigits(item.position)

  return (
    <li className={open ? 'module is-open' : 'module'}>
      <div className="module-head">
        <div className="module-toggle">
          <span aria-hidden="true" className="module-index">
            {rank}
          </span>
          <div className="module-copy">
            <span className="module-type">Module {rank}</span>
            <h3 className="module-title">
              <Link to={modulePath(item.slug)}>{item.title}</Link>
            </h3>
            <p className="module-description">{item.summary}</p>
            <span className="module-meta">{twoDigits(item.articles.length)} bài viết</span>
          </div>
        </div>
        <div className="module-aside">
          <button
            type="button"
            className="module-chevron"
            aria-expanded={open}
            aria-controls={panelId}
            aria-label={`Mở hoặc thu gọn các bài trong ${item.title}`}
            onClick={onToggle}
          >
            <span aria-hidden="true" className="chevron">
              ⌄
            </span>
          </button>
          <Link className="module-open" to={modulePath(item.slug)} aria-label={`Mở trang Module ${item.title}`}>
            Mở Module <span aria-hidden="true">↗</span>
          </Link>
        </div>
      </div>
      <div id={panelId} className="module-panel" hidden={!open}>
        <div className="module-panel-header">
          <span>Các bài đọc trong Module</span>
          <small>Chọn bài để đọc ngay</small>
        </div>
        <ol className="article-list" aria-label={`Các bài viết trong ${item.title}`}>
          {item.articles.map((article) => (
            <li key={article.id}>
              <Link to={articlePath(article.slug)}>
                <span className="article-title">{article.title}</span>
                <span aria-hidden="true" className="article-arrow">
                  ↗
                </span>
              </Link>
            </li>
          ))}
        </ol>
      </div>
    </li>
  )
}
