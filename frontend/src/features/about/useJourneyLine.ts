import { useEffect, type RefObject } from 'react'

/**
 * The line of light down the About page: it lights up as the reader scrolls,
 * and each chapter's station lights when the line reaches it. At the end the
 * sun's line runs back up. With reduced motion, the whole line is lit at once.
 * The line is decoration; every chapter reads the same without it.
 */
export function useJourneyLine(rootRef: RefObject<HTMLElement | null>): void {
  useEffect(() => {
    const root = rootRef.current
    const journey = root?.querySelector<HTMLElement>('.journey')
    const endStation = root?.querySelector<HTMLElement>('.journey-end')
    const dawn = root?.querySelector<HTMLElement>('.chapter-dawn')
    const returnLit = root?.querySelector<HTMLElement>('.return-lit')
    if (!root || !journey || !endStation || !dawn || !returnLit) {
      return undefined
    }
    const stations = Array.from(journey.querySelectorAll<HTMLElement>('.station'))
    const query = typeof window.matchMedia === 'function' ? window.matchMedia('(prefers-reduced-motion: reduce)') : null
    const reduced = () => query?.matches === true

    let trackHeight = 0
    let frame = 0

    function measure() {
      const j = journey!.getBoundingClientRect()
      const e = endStation!.getBoundingClientRect()
      trackHeight = Math.round(e.top - j.top + e.height / 2)
      journey!.style.setProperty('--track', `${trackHeight}px`)
    }

    function update() {
      frame = 0
      const j = journey!.getBoundingClientRect()
      const lit = reduced() ? trackHeight : Math.max(0, Math.min(trackHeight, window.innerHeight * 0.8 - j.top))
      journey!.classList.toggle('is-dark', lit < 2)
      journey!.style.setProperty('--lit', `${lit}px`)
      for (const station of stations) {
        const y = station.getBoundingClientRect().top - j.top + station.offsetHeight / 2
        station.classList.toggle('is-lit', y <= lit + 1)
      }
      const d = dawn!.getBoundingClientRect()
      const full = returnLit!.parentElement?.offsetHeight ?? 0
      const progress = reduced() ? 1 : Math.max(0, Math.min(1, (window.innerHeight - d.bottom + full) / (full * 0.85)))
      returnLit!.style.setProperty('--ret', `${Math.round(progress * full)}px`)
    }

    function schedule() {
      if (frame === 0) {
        frame = requestAnimationFrame(update)
      }
    }

    function remeasure() {
      measure()
      update()
    }

    remeasure()
    window.addEventListener('scroll', schedule, { passive: true })
    window.addEventListener('resize', remeasure)
    window.addEventListener('load', remeasure)
    query?.addEventListener?.('change', remeasure)
    return () => {
      window.removeEventListener('scroll', schedule)
      window.removeEventListener('resize', remeasure)
      window.removeEventListener('load', remeasure)
      query?.removeEventListener?.('change', remeasure)
      if (frame !== 0) {
        cancelAnimationFrame(frame)
      }
    }
  }, [rootRef])
}
