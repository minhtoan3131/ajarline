import { HEADING_ID_PREFIX } from '../../content-rendering/headingId'

/** One heading of an Article. The id exists in the page. */
export interface OutlineItem {
  id: string
  text: string
  level: 2 | 3
}

const OUTLINE_SELECTOR = `h2[id^="${HEADING_ID_PREFIX}"], h3[id^="${HEADING_ID_PREFIX}"]`

/**
 * Lists the h2 and h3 of rendered content, in page order.
 * Only headings with an id made by the renderer count. The footnote title
 * has another id, so it is left out.
 */
export function articleOutlineOf(container: ParentNode): OutlineItem[] {
  return Array.from(container.querySelectorAll(OUTLINE_SELECTOR), (heading): OutlineItem => ({
    id: heading.id,
    text: heading.textContent?.trim() ?? '',
    level: heading.tagName === 'H2' ? 2 : 3,
  }))
}
