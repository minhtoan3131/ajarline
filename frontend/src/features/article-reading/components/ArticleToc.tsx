import { useLayoutEffect, useState, type RefObject } from 'react'

import { articleOutlineOf, type OutlineItem } from '../model/articleOutline'

interface ArticleTocProps {
  /** The element that holds the rendered body. */
  bodyRef: RefObject<HTMLElement | null>
  /** Read again when the text changes. */
  bodyMarkdown: string
}

/**
 * Table of contents of an Article. It reads the headings from the page after
 * the body is drawn, so the links always match the heading ids. It draws
 * nothing when the body has no h2 or h3.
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
    <aside className="reader-article-side">
      <nav className="reader-toc" aria-label="Mục lục bài viết">
        <p className="reader-toc-title">Trong bài này</p>
        <ol>
          {outline.map((item) => (
            <li key={item.id} className={item.level === 3 ? 'reader-toc-sub' : undefined}>
              <a href={`#${item.id}`}>{item.text}</a>
            </li>
          ))}
        </ol>
      </nav>
    </aside>
  )
}
