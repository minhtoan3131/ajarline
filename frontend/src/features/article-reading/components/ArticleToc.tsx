import { useEffect, useLayoutEffect, useRef, useState, type RefObject } from 'react'

import { articleOutlineOf, type OutlineItem } from '../model/articleOutline'

interface ArticleTocProps {
  /** The element that holds the rendered body. */
  bodyRef: RefObject<HTMLElement | null>
  /** Read again when the text changes. */
  bodyMarkdown: string
}

/**
 * A heading counts as "being read" once its top passes this line, in px from
 * the top of the window: the sticky header, the reading bar and some air.
 */
const READING_LINE = 140

/**
 * Table of contents of an Article, "Trong bài này". It reads the headings
 * from the page after the body is drawn, so the links always match the
 * heading ids. It must come after the body in the DOM, so the body ref is set
 * when it reads. It draws nothing when the body has no h2 or h3.
 *
 * It marks the section being read (`aria-current="location"`), so a long
 * Article always answers "where am I". On a narrower window it is a bar that
 * names that section and opens the list; on a wide one the bar is hidden and
 * the list is always shown (ArticlePage.css).
 */
export function ArticleToc({ bodyRef, bodyMarkdown }: ArticleTocProps) {
  const [outline, setOutline] = useState<OutlineItem[]>([])
  const [currentId, setCurrentId] = useState<string | null>(null)
  const [open, setOpen] = useState(false)
  const toggleRef = useRef<HTMLButtonElement>(null)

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

  useEffect(() => {
    if (!open) {
      return
    }
    function closeOnEscape(event: KeyboardEvent) {
      if (event.key === 'Escape') {
        setOpen(false)
        toggleRef.current?.focus()
      }
    }
    document.addEventListener('keydown', closeOnEscape)
    return () => document.removeEventListener('keydown', closeOnEscape)
  }, [open])

  if (outline.length === 0) {
    return null
  }
  // Before the first heading is reached, the bar names the first section.
  const reading = outline.find((item) => item.id === currentId) ?? outline[0]
  return (
    <nav aria-label="Mục lục bài viết" className="toc">
      <p aria-hidden="true" className="side-title toc-title">
        Trong bài này
      </p>
      <button
        ref={toggleRef}
        type="button"
        className="toc-toggle"
        aria-expanded={open}
        aria-controls="toc-list"
        onClick={() => setOpen((value) => !value)}
      >
        <span aria-hidden="true" className="toc-dot" />
        <span className="toc-label">Đang đọc</span>
        <span className="toc-current">{reading.text}</span>
        <svg aria-hidden="true" className="chevron" width="16" height="16" viewBox="0 0 16 16" fill="none">
          <path d="M4 6l4 4 4-4" stroke="currentColor" strokeWidth="1.6" strokeLinecap="round" strokeLinejoin="round" />
        </svg>
        <span className="visually-hidden">. Mục lục bài viết</span>
      </button>
      <ol className={open ? 'toc-list is-open' : 'toc-list'} id="toc-list">
        {outline.map((item) => (
          <li key={item.id} className={item.level === 3 ? 'toc-sub' : undefined}>
            <a
              href={`#${item.id}`}
              aria-current={item.id === currentId ? 'location' : undefined}
              onClick={() => setOpen(false)}
            >
              {item.text}
            </a>
          </li>
        ))}
      </ol>
    </nav>
  )
}
