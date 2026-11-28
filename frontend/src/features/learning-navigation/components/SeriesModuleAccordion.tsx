import { Link } from 'react-router'

import { illustrations } from '../../../shared/assets/illustrations'

import { articlePath } from '../../article-reading/articleRoutes'
import { seriesIndexPath, modulePath } from '../learningRoutes'
import type { SeriesModuleItem } from '../model/publicSeries'
import { moduleAnchor } from './moduleAnchor'
import type { OpenModules } from './useOpenModules'

/** With one Module there is nothing to open all at once. */
const OPEN_ALL_FROM = 2

function twoDigits(value: number): string {
  return String(value).padStart(2, '0')
}

/**
 * The Module section of Series Home: the Modules as lamps on one dotted route,
 * in the suggested order, ending in a point of light with ways to go on.
 * The Module title, with its arrow, is the only link to Module Home; the
 * "N bài viết" button opens and closes the Article list, so the two controls
 * never overlap. The styles are in SeriesPage.css.
 */
export function SeriesModuleAccordion({ modules, view }: { modules: SeriesModuleItem[]; view: OpenModules }) {
  const { openIds, allOpen, toggle, setAll } = view

  return (
    <section aria-labelledby="modules-title" className="curriculum" id="modules">
      <div className="shell">
        <div className="curriculum-head">
          <div>
            <h2 id="modules-title">Lộ trình các Module</h2>
            <p className="curriculum-hint">
              Đi theo thứ tự đề xuất. Mở một Module để xem các bài bên trong; tên Module dẫn tới trang riêng của Module.
            </p>
          </div>
          {modules.length >= OPEN_ALL_FROM && (
            // Names the Articles, so it never reads as "open every Module page".
            // The label carries the state, so the button has no aria-expanded.
            <button type="button" className="button-line expand-all" onClick={() => setAll(!allOpen)}>
              <ChevronsIcon up={allOpen} />
              <span>{allOpen ? 'Ẩn tất cả bài viết' : 'Hiện tất cả bài viết'}</span>
            </button>
          )}
        </div>
        <div className="route">
          <ol className="stations" aria-label="Danh sách Module theo thứ tự">
            {modules.map((item) => (
              <Station key={item.id} item={item} open={openIds.has(item.id)} onToggle={() => toggle(item.id)} />
            ))}
          </ol>
          <div className="route-end">
            <div aria-hidden="true" className="route-end-mark">
              <span />
            </div>
            <div className="route-end-box">
              <div>
                <p className="route-end-title">Cuối lộ trình</p>
                <p>Muốn học tiếp một mạch khác? Xem các Series đang công khai, hoặc bắt đầu lại từ một chủ đề.</p>
                <div className="route-end-links">
                  <Link className="button-line" to={seriesIndexPath()}>
                    Xem các Series khác
                  </Link>
                  <Link className="button-line" to="/topics">
                    Xem các chủ đề
                  </Link>
                </div>
              </div>
              <img
                alt=""
                className="route-end-scene"
                decoding="async"
                height="360"
                loading="lazy"
                src={illustrations.pathNight}
                width="640"
              />
            </div>
          </div>
        </div>
      </div>
    </section>
  )
}

function Station({ item, open, onToggle }: { item: SeriesModuleItem; open: boolean; onToggle: () => void }) {
  const panelId = `module-panel-${item.id}`
  const count = `${item.articles.length} bài viết`

  return (
    <li className="station" id={moduleAnchor(item.position)}>
      <div aria-hidden="true" className="station-mark">
        <img alt="" decoding="async" height="64" loading="lazy" src={illustrations.spotModule} width="64" />
        <span className="station-no">{twoDigits(item.position)}</span>
      </div>
      <div className="station-box">
        <div className="station-top">
          <div>
            <h3 className="station-title">
              <Link to={modulePath(item.slug)}>
                <span className="station-title-text">{item.title}</span>
                <ArrowIcon />
              </Link>
            </h3>
            <p className="station-summary">{item.summary}</p>
          </div>
          <button
            type="button"
            className="station-toggle"
            aria-expanded={open}
            aria-controls={panelId}
            aria-label={`${count} trong ${item.title}`}
            onClick={onToggle}
          >
            <span>{count}</span>
            <ChevronIcon />
          </button>
        </div>
        <div id={panelId} className="lessons-panel" hidden={!open}>
          <ol className="lessons" aria-label={`Các bài viết trong ${item.title}`}>
            {item.articles.map((article) => (
              <li key={article.id} className="lesson">
                <span aria-hidden="true" className="lesson-no">
                  {item.position}.{article.position}
                </span>
                <div className="lesson-body">
                  <Link to={articlePath(article.slug)}>{article.title}</Link>
                  {article.summary && <p>{article.summary}</p>}
                </div>
              </li>
            ))}
          </ol>
        </div>
      </div>
    </li>
  )
}

/** Marks the Module title as a way to its own page, not just underlined text. */
function ArrowIcon() {
  return (
    <svg aria-hidden="true" className="station-arrow" width="18" height="18" viewBox="0 0 18 18" fill="none">
      <path d="M5 13L13 5M6.5 5H13v6.5" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}

/** Two chevrons: the action covers every Module, unlike the one chevron of a Module toggle. */
function ChevronsIcon({ up }: { up: boolean }) {
  const path = up ? 'M4 8.5l4-4 4 4M4 12.5l4-4 4 4' : 'M4 3.5l4 4 4-4M4 7.5l4 4 4-4'
  return (
    <svg aria-hidden="true" width="16" height="16" viewBox="0 0 16 16" fill="none">
      <path d={path} stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}

function ChevronIcon() {
  return (
    <svg aria-hidden="true" className="chevron" width="16" height="16" viewBox="0 0 16 16" fill="none">
      <path d="M4 6l4 4 4-4" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}
