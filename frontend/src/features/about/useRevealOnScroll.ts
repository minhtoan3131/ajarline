import { useLayoutEffect, type RefObject } from 'react'

const HIDDEN_CLASS = 'reader-reveal-hidden'

function canAnimate(): boolean {
  if (typeof IntersectionObserver === 'undefined') {
    return false
  }
  const prefersReducedMotion =
    typeof window.matchMedia === 'function' && window.matchMedia('(prefers-reduced-motion: reduce)').matches
  return !prefersReducedMotion
}

/**
 * Fades in every `data-reveal` element inside the root when it enters the
 * view. Nothing is hidden when the browser has no IntersectionObserver or the
 * reader prefers reduced motion, so the content never depends on the effect.
 */
export function useRevealOnScroll(rootRef: RefObject<HTMLElement | null>): void {
  useLayoutEffect(() => {
    const root = rootRef.current
    if (root === null || !canAnimate()) {
      return
    }

    const targets = Array.from(root.querySelectorAll('[data-reveal]'))
    const observer = new IntersectionObserver(
      (entries) => {
        for (const entry of entries) {
          if (entry.isIntersecting) {
            entry.target.classList.remove(HIDDEN_CLASS)
            observer.unobserve(entry.target)
          }
        }
      },
      { threshold: 0.12, rootMargin: '0px 0px -5% 0px' },
    )

    for (const target of targets) {
      target.classList.add(HIDDEN_CLASS)
      observer.observe(target)
    }

    return () => {
      observer.disconnect()
      for (const target of targets) {
        target.classList.remove(HIDDEN_CLASS)
      }
    }
  }, [rootRef])
}
