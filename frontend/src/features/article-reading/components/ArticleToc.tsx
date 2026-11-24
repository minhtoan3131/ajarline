import { useEffect, useLayoutEffect, useState, type RefObject } from 'react'

import { articleOutlineOf, type OutlineItem } from '../model/articleOutline'

interface ArticleTocProps {
  /** The element that holds the rendered body. */
  bodyRef: RefObject<HTMLElement | null>
  /** Read again when the text changes. */
  bodyMarkdown: string
}

/**
 * A heading counts as "being read" once its top passes this line, in px from
 * the top of the window: the sticky header plus some air.
 */
const READING_LINE = 120

/**
 * Table of contents of an Article, "Trong bài này". It reads the headings
 * from the page after the body is drawn, so the links always match the
 * heading ids. It must come after the body in the DOM, so the body ref is set
 * when it reads. It draws nothing when the body has no h2 or h3.
 *
 * It marks the section being read (`aria-current="location"`), so a long
 * Article always answers "where am I". On a narrow window the list folds
 * behind a button, so the text starts near the top; on a wide one the button
 * is hidden and the list is always shown (ArticlePage.css).
 */
export function ArticleToc({ bodyRef, bodyMarkdown }: ArticleTocProps) {
  const [outline, setOutline] = useState<OutlineItem[]>([])
  const [currentId, setCurrentId] = useState<string | null>(null)
  const [open, setOpen] = useState(false)

  useLayoutEffect(() => {
    const body = bodyRef.current
    setOutline(body === null ? [] : articleOutlineOf(body))
  }, [bodyRef, bodyMarkdown])

  useEffect(() => {
    if (outline.length === 0) {
      return
    }
    let frame = 0
    function update() {
      frame = 0
      let current: string | null = null
      for (const item of outline) {
        const heading = document.getElementById(item.id)
        if (heading !== null && heading.getBoundingClientRect().top <= READING_LINE) {
          current = item.id
        }
      }
      // A short last section never reaches the line: at the end of the page it is the one being read.
      const atEnd = window.innerHeight + window.scrollY >= document.documentElement.scrollHeight - 2
      setCurrentId(atEnd && window.scrollY > 0 ? outline[outline.length - 1].id : current)
    }
    function schedule() {
      if (frame === 0) {
        frame = requestAnimationFrame(update)
      }
    }
    update()
    window.addEventListener('scroll', schedule, { passive: true })
    window.addEventListener('resize', schedule)
    return () => {
      window.removeEventListener('scroll', schedule)
      window.removeEventListener('resize', schedule)
      cancelAnimationFrame(frame)
    }
  }, [outline])

  if (outline.length === 0) {
    return null
  }
  return (
    <nav aria-label="Mục lục bài viết" className="toc">
      <p aria-hidden="true" className="side-title toc-title">
        Trong bài này
      </p>
      <button
        type="button"
        className="toc-toggle"
        aria-expanded={open}
        aria-controls="toc-list"
        onClick={() => setOpen((value) => !value)}
      >
        <span>Trong bài này</span>
        <span className="toc-count">{outline.length} mục</span>
        <svg aria-hidden="true" className="chevron" width="16" height="16" viewBox="0 0 16 16" fill="none">
          <path d="M4 6l4 4 4-4" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" />
        </svg>
      </button>
      <ol className={open ? 'toc-list is-open' : 'toc-list'} id="toc-list">
        {outline.map((item) => (
          <li key={item.id} className={item.level === 3 ? 'toc-sub' : undefined}>
            <a href={`#${item.id}`} aria-current={item.id === currentId ? 'location' : undefined}>
              {item.text}
            </a>
          </li>
        ))}
      </ol>
    </nav>
  )
}
