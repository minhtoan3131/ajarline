import { useLayoutEffect, useState, type RefObject } from 'react'

import { articleOutlineOf, type OutlineItem } from '../model/articleOutline'

interface ArticleTocProps {
  /** The element that holds the rendered body. */
  bodyRef: RefObject<HTMLElement | null>
  /** Read again when the text changes. */
  bodyMarkdown: string
}

/**
 * Table of contents of an Article, "Trong bài này" in the reference page. It
 * reads the headings from the page after the body is drawn, so the links
 * always match the heading ids. It must come after the body in the DOM, so
 * the body ref is set when it reads. It draws nothing when the body has no
 * h2 or h3. An h3 is kept, one step in (the reference shows only h2).
 * Class names follow the reference page; the styles are in ArticlePage.css.
 */
export function ArticleToc({ bodyRef, bodyMarkdown }: ArticleTocProps) {
  const [outline, setOutline] = useState<OutlineItem[]>([])

  useLayoutEffect(() => {
    const body = bodyRef.current
    setOutline(body === null ? [] : articleOutlineOf(body))
  }, [bodyRef, bodyMarkdown])

  if (outline.length === 0) {
    return null
  }
  return (
    <nav aria-label="Mục lục bài viết">
      <p className="aside-title">Trong bài này</p>
      <ol className="toc">
        {outline.map((item) => (
          <li key={item.id} className={item.level === 3 ? 'toc-sub' : undefined}>
            <a href={`#${item.id}`}>{item.text}</a>
          </li>
        ))}
      </ol>
    </nav>
  )
}
