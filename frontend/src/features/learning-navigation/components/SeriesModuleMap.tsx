import type { SeriesModuleItem } from '../model/publicSeries'
import { moduleAnchor } from './moduleAnchor'

/**
 * The route at a glance, beside the overview. Each stop goes to its Module on
 * this page and opens it.
 */
export function SeriesModuleMap({ modules, onGo }: { modules: SeriesModuleItem[]; onGo: (id: string) => void }) {
  return (
    <nav aria-labelledby="series-map-title" className="map">
      <p className="map-title" id="series-map-title">
        Lộ trình gồm
      </p>
      <p className="map-sub">Bấm để tới Module và mở danh sách bài.</p>
      <ol>
        {modules.map((item) => (
          <li key={item.id}>
            <a href={`#${moduleAnchor(item.position)}`} onClick={() => onGo(item.id)}>
              <span aria-hidden="true" className="map-dot" />
              <span>
                <span className="map-no">Module {String(item.position).padStart(2, '0')}</span>
                <span className="map-name">{item.title}</span>
                <span className="map-meta">{item.articles.length} bài viết</span>
              </span>
            </a>
          </li>
        ))}
      </ol>
    </nav>
  )
}
