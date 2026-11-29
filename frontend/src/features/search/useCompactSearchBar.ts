import { useEffect, type RefObject } from 'react'

/** The shortest scroll over which the bar closes up. */
const MIN_DISTANCE = 120

/**
 * Closes the search box and the type filter up into a bar under the header, in
 * step with the scroll. The bar docks the moment it would pass under the
 * header, so it never jumps and never drops over the results. From there it
 * shrinks as the page moves on, and scrolling back opens it again.
 *
 * The styles draw every step from `--p`, which goes from 0 (docked, still its
 * own size) to 1 (compact). The slot keeps the height the bar had, so nothing
 * on the page moves. The compact height is the `--pinned-bar` value of the
 * styles. The hook writes to the elements itself, because it runs on every
 * scroll step.
 *
 * @param slotRef the box that holds the bar, which is its only child
 */
export function useCompactSearchBar(slotRef: RefObject<HTMLDivElement | null>): void {
  useEffect(() => {
    let distance = MIN_DISTANCE

    function undock(slot: HTMLElement, bar: HTMLElement) {
      bar.classList.remove('is-docked', 'is-compact')
      bar.removeAttribute('style')
      slot.style.height = ''
    }

    /** Records the size of the open bar, while it is still in the page. */
    function dock(slot: HTMLElement, bar: HTMLElement) {
      const height = bar.offsetHeight
      const filters = bar.querySelector<HTMLElement>('[role="group"]')
      bar.style.setProperty('--slot-width', `${slot.offsetWidth}px`)
      bar.style.setProperty('--filters-height', `${filters?.offsetHeight ?? 0}px`)
      slot.style.height = `${height}px`
      const compact = parseFloat(getComputedStyle(slot).getPropertyValue('--pinned-bar')) || 0
      distance = Math.max(height - compact, MIN_DISTANCE)
      bar.classList.add('is-docked')
    }

    function update() {
      const slot = slotRef.current
      const bar = slot?.firstElementChild
      if (!slot || !(bar instanceof HTMLElement)) {
        return
      }
      const under = document.querySelector('.reader-header')?.getBoundingClientRect().bottom ?? 0
      const passed = under - slot.getBoundingClientRect().top
      if (window.scrollY <= 0 || passed <= 0) {
        undock(slot, bar)
        return
      }
      if (!bar.classList.contains('is-docked')) {
        dock(slot, bar)
      }
      const progress = Math.min(passed / distance, 1)
      bar.style.setProperty('--p', progress.toFixed(3))
      bar.classList.toggle('is-compact', progress === 1)
    }

    // A new width gives the open bar a new size, so it is measured again.
    function measureAgain() {
      const slot = slotRef.current
      const bar = slot?.firstElementChild
      if (slot && bar instanceof HTMLElement) {
        undock(slot, bar)
        update()
      }
    }

    update()
    window.addEventListener('scroll', update, { passive: true })
    window.addEventListener('resize', measureAgain)
    return () => {
      window.removeEventListener('scroll', update)
      window.removeEventListener('resize', measureAgain)
    }
  }, [slotRef])
}
