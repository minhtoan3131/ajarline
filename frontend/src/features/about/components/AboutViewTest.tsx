import { render, screen, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { EDITORIAL_PROFILE } from '../../../shared/content/editorialProfile'
import { AboutView } from './AboutView'

// Only a router: there is no HttpClientProvider, so the page cannot call the API.
function renderAbout() {
  return render(
    <MemoryRouter>
      <AboutView />
    </MemoryRouter>,
  )
}

const HIDDEN_CLASS = 'reader-reveal-hidden'

// A small stand-in for IntersectionObserver that the test can drive by hand.
class FakeIntersectionObserver {
  static instances: FakeIntersectionObserver[] = []

  observed = new Set<Element>()
  private callback: IntersectionObserverCallback

  constructor(callback: IntersectionObserverCallback) {
    this.callback = callback
    FakeIntersectionObserver.instances.push(this)
  }

  observe(element: Element) {
    this.observed.add(element)
  }

  unobserve(element: Element) {
    this.observed.delete(element)
  }

  disconnect() {
    this.observed.clear()
  }

  reveal(element: Element) {
    const entry = { isIntersecting: true, target: element } as IntersectionObserverEntry
    this.callback([entry], this as unknown as IntersectionObserver)
  }
}

function revealTargets(): Element[] {
  return Array.from(document.querySelectorAll('[data-reveal]'))
}

beforeEach(() => {
  FakeIntersectionObserver.instances = []
})

describe('AboutView', () => {
  it('render_ShouldShowPageWithoutHttpClient_WhenAboutIsRendered', () => {
    renderAbout()

    expect(
      screen.getByRole('heading', { level: 1, name: 'Một khoảng học riêng tư, nhưng không đóng kín.' }),
    ).toBeInTheDocument()
  })

  it('render_ShouldShowChaptersFromNameToClosing_WhenAboutIsRendered', () => {
    renderAbout()

    const headings = screen.getAllByRole('heading', { level: 2 }).map((heading) => heading.textContent)
    expect(headings).toEqual([
      'Ajar + line.',
      'Học công nghệ không nhất thiết phải giống theo dõi một feed.',
      'Không phải mọi nội dung đều cần được tổ chức theo cùng một cách.',
      'Niềm tin không đến từ việc tự nói mình đáng tin.',
      'Độc lập, nhỏ gọn và không giả vờ là một tổ chức lớn.',
      'Học trong một khoảng riêng. Chia sẻ khi đã hiểu.',
    ])
  })

  it('render_ShouldShowProfileFromEditorialProfile_WhenAboutIsRendered', () => {
    renderAbout()

    const section = screen.getByRole('region', { name: 'Độc lập, nhỏ gọn và không giả vờ là một tổ chức lớn.' })
    expect(within(section).getByText(EDITORIAL_PROFILE.responsibilityLabel)).toBeInTheDocument()
    expect(within(section).getByText(EDITORIAL_PROFILE.displayName)).toBeInTheDocument()
    expect(within(section).getByText(EDITORIAL_PROFILE.shortBio)).toBeInTheDocument()
  })

  it('render_ShouldLinkClosingToSeriesNewsAndSearchInSameTab_WhenAboutIsRendered', () => {
    renderAbout()

    const next = within(screen.getByRole('navigation', { name: 'Đi tiếp' }))
    const expected = [
      ['Xem các Series', '/series'],
      ['Đọc tin công nghệ', '/news'],
      ['Tìm kiếm', '/search'],
    ]
    expect(next.getAllByRole('link')).toHaveLength(expected.length)
    for (const [name, href] of expected) {
      const link = next.getByRole('link', { name })
      expect(link).toHaveAttribute('href', href)
      expect(link).not.toHaveAttribute('target')
    }
  })

  it('render_ShouldUseLabelTinCongNghe_WhenAboutIsRendered', () => {
    renderAbout()

    expect(screen.queryByText(/Tin chọn lọc/)).toBeNull()
  })

  it('render_ShouldNeverOfferALearningDestination_WhenAboutIsRendered', () => {
    renderAbout()

    // ux/ia-screens.md: there is no public "Học" destination.
    expect(screen.queryByRole('link', { name: /Mở Học|^Học$/ })).toBeNull()
  })

  it('render_ShouldLinkEachWayOfContentToItsBrowsePage_WhenAboutIsRendered', () => {
    renderAbout()

    const ways = within(screen.getByRole('list', { name: 'Bốn cách tổ chức nội dung' }))
    expect(ways.getAllByRole('listitem')).toHaveLength(4)
    expect(ways.getByRole('link', { name: 'Xem các Series' })).toHaveAttribute('href', '/series')
    expect(ways.getByRole('link', { name: 'Xem các bài độc lập' })).toHaveAttribute('href', '/articles?standalone=true')
    expect(ways.getByRole('link', { name: 'Xem tin công nghệ' })).toHaveAttribute('href', '/news')
  })

  it('render_ShouldSetTabTitle_WhenAboutIsRendered', () => {
    renderAbout()

    expect(document.title).toBe('Về Ajarline · Ajarline')
  })

  it('render_ShouldKeepEverySectionVisible_WhenIntersectionObserverIsMissing', () => {
    vi.stubGlobal('IntersectionObserver', undefined)

    renderAbout()

    expect(revealTargets().length).toBeGreaterThan(0)
    expect(document.querySelectorAll(`.${HIDDEN_CLASS}`)).toHaveLength(0)
  })

  it('render_ShouldHideEverySectionUntilItEntersView_WhenObserverIsAvailable', () => {
    vi.stubGlobal('IntersectionObserver', FakeIntersectionObserver)

    renderAbout()

    const count = revealTargets().length
    expect(document.querySelectorAll(`.${HIDDEN_CLASS}`)).toHaveLength(count)
    expect(FakeIntersectionObserver.instances[0].observed.size).toBe(count)
  })

  it('reveal_ShouldShowSectionAndStopWatchingIt_WhenSectionEntersView', () => {
    vi.stubGlobal('IntersectionObserver', FakeIntersectionObserver)
    renderAbout()
    const targets = revealTargets()
    const [first] = targets
    const observer = FakeIntersectionObserver.instances[0]

    observer.reveal(first)

    expect(first).not.toHaveClass(HIDDEN_CLASS)
    expect(document.querySelectorAll(`.${HIDDEN_CLASS}`)).toHaveLength(targets.length - 1)
    expect(observer.observed.has(first)).toBe(false)
    expect(observer.observed.size).toBe(targets.length - 1)
  })

  it('render_ShouldKeepEverySectionVisible_WhenReducedMotionIsPreferred', () => {
    vi.stubGlobal('IntersectionObserver', FakeIntersectionObserver)
    vi.stubGlobal('matchMedia', () => ({ matches: true }))

    renderAbout()

    expect(document.querySelectorAll(`.${HIDDEN_CLASS}`)).toHaveLength(0)
    expect(FakeIntersectionObserver.instances).toHaveLength(0)
  })

  it('unmount_ShouldStopObservingAndLeaveNothingHidden_WhenAboutIsClosed', () => {
    vi.stubGlobal('IntersectionObserver', FakeIntersectionObserver)
    const { unmount } = renderAbout()
    const targets = revealTargets()

    unmount()

    expect(FakeIntersectionObserver.instances[0].observed.size).toBe(0)
    expect(targets.some((target) => target.classList.contains(HIDDEN_CLASS))).toBe(false)
  })
})
