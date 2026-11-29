import { useEffect, useRef, type RefObject } from 'react'

/**
 * A thin line under the header that grows while the reader moves through the
 * body of a News item. It is decoration: it adds nothing a screen reader needs.
 */
export function ReadingProgress({ target }: { target: RefObject<HTMLElement | null> }) {
  const bar = useRef<HTMLDivElement>(null)

  useEffect(() => {
    function update() {
      const body = target.current
      const line = bar.current
      if (body === null || line === null) {
        return
      }
      // Starts when the body reaches 40% of the screen and ends near its last lines.
      const box = body.getBoundingClientRect()
      const total = Math.max(1, box.height - window.innerHeight * 0.6)
      const done = Math.min(1, Math.max(0, (window.innerHeight * 0.4 - box.top) / total))
      line.style.transform = `scaleX(${done})`
    }

    update()
    window.addEventListener('scroll', update, { passive: true })
    window.addEventListener('resize', update)
    return () => {
      window.removeEventListener('scroll', update)
      window.removeEventListener('resize', update)
    }
  }, [target])

  return <div aria-hidden="true" className="news-progress" ref={bar} />
}
