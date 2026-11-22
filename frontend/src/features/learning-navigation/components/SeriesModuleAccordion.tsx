import { useState } from 'react'
import { Link } from 'react-router'

import { articlePath } from '../../article-reading/articleRoutes'
import { modulePath } from '../learningRoutes'
import type { SeriesModuleItem } from '../model/publicSeries'

/** A Series with fewer Modules than this does not need an open-all button. */
const OPEN_ALL_FROM = 3

/**
 * The Modules of a Series, one row each. The first Module starts open.
 * The toggle button and the Module link are separate controls.
 */
export function SeriesModuleAccordion({ modules }: { modules: SeriesModuleItem[] }) {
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
    <>
      {modules.length >= OPEN_ALL_FROM && (
        <div className="reader-modules-bar">
          <button type="button" className="reader-button" onClick={() => setAll(!allOpen)}>
            {allOpen ? 'Thu gọn tất cả' : 'Mở tất cả'}
          </button>
        </div>
      )}
      <ol className="reader-module-list">
        {modules.map((item) => {
          const open = openIds.has(item.id)
          const panelId = `module-panel-${item.id}`
          return (
            <li key={item.id} className="reader-module">
              <div className="reader-module-head">
                <button
                  type="button"
                  className="reader-module-toggle"
                  aria-expanded={open}
                  aria-controls={panelId}
                  aria-label={`Mở hoặc thu gọn các bài trong ${item.title}`}
                  onClick={() => toggle(item.id)}
                >
                  <span aria-hidden="true" className="reader-module-chevron">
                    ›
                  </span>
                </button>
                <div className="reader-module-copy">
                  <p className="reader-module-rank">
                    <span>Module {item.position}</span>
                    <span>{item.articles.length} bài viết</span>
                  </p>
                  <h3>
                    <Link to={modulePath(item.slug)}>{item.title}</Link>
                  </h3>
                  <p className="reader-content-summary">{item.summary}</p>
                </div>
              </div>
              <div id={panelId} className="reader-module-panel" hidden={!open}>
                <ol className="reader-module-articles" aria-label={`Các bài viết trong ${item.title}`}>
                  {item.articles.map((article) => (
                    <li key={article.id}>
                      <Link to={articlePath(article.slug)}>{article.title}</Link>
                    </li>
                  ))}
                </ol>
              </div>
            </li>
          )
        })}
      </ol>
    </>
  )
}
