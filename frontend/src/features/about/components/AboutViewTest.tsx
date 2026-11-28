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
      screen.getByRole('heading', { level: 1, name: 'Có một căn phòng vẫn sáng đèn, và ô cửa sổ không khép hẳn.' }),
    ).toBeInTheDocument()
  })

  it('render_ShouldShowTheNightFromTheNameToDawn_WhenAboutIsRendered', () => {
    renderAbout()

    const headings = screen.getAllByRole('heading', { level: 2 }).map((heading) => heading.textContent)
    expect(headings).toEqual([
      'Một đêm, từ lúc lên đèn tới khi trời sáng',
      // The text for readers, then the drawn word, which is hidden from them (aria-hidden).
      'Ajar + line.Ajarline.',
      'Học công nghệ một mình thì dễ lạc giữa quá nhiều thứ đang ồn.',
      'Ánh sáng lọt ra phải là ánh sáng thật.',
      'Phía sau là một người, không phải một tổ chức.',
      'Rồi trời sáng, và ánh sáng đi theo chiều ngược lại.',
      'Cửa vẫn hé, dù sáng nay có nắng hay không.',
    ])
  })

  it('render_ShouldLinkTheContentsToEveryChapter_WhenAboutIsRendered', () => {
    renderAbout()

    const toc = within(screen.getByRole('navigation', { name: 'Một đêm, từ lúc lên đèn tới khi trời sáng' }))
    const links = toc.getAllByRole('link')
    expect(links).toHaveLength(5)
    for (const link of links) {
      const id = link.getAttribute('href')?.slice(1) ?? ''
      expect(document.getElementById(id)).not.toBeNull()
    }
  })

  it('render_ShouldShowFiveVowsInOrder_WhenAboutIsRendered', () => {
    renderAbout()

    const vows = within(screen.getByRole('list', { name: 'Năm lời hứa' }))
    expect(vows.getAllByRole('listitem')).toHaveLength(5)
    expect(vows.getByRole('heading', { name: 'Sai thì sửa.' })).toBeInTheDocument()
  })

  it('render_ShouldShowProfileFromEditorialProfile_WhenAboutIsRendered', () => {
    renderAbout()

    const section = screen.getByRole('region', { name: 'Phía sau là một người, không phải một tổ chức.' })
    expect(within(section).getByText(EDITORIAL_PROFILE.responsibilityLabel)).toBeInTheDocument()
    expect(within(section).getByText(EDITORIAL_PROFILE.displayName)).toBeInTheDocument()
    expect(within(section).getByText(EDITORIAL_PROFILE.shortBio)).toBeInTheDocument()
  })

  it('render_ShouldLinkTheWayOnToTheFourCornersInSameTab_WhenAboutIsRendered', () => {
    renderAbout()

    const next = within(screen.getByRole('navigation', { name: 'Đi tiếp' }))
    const expected = [
      ['Series', '/series'],
      ['Chủ đề', '/topics'],
      ['Tin công nghệ', '/news'],
      ['Tìm kiếm', '/search'],
      ['hoặc quay về Trang chủ', '/'],
    ]
    expect(next.getAllByRole('link')).toHaveLength(expected.length)
    for (const [name, href] of expected) {
      const link = next.getByRole('link', { name: new RegExp(`^${name}`) })
      expect(link).toHaveAttribute('href', href)
      expect(link).not.toHaveAttribute('target')
    }
  })

  it('render_ShouldNeverOfferALearningDestination_WhenAboutIsRendered', () => {
    renderAbout()

    // ux/ia-screens.md: there is no public "Học" destination.
    expect(screen.queryByRole('link', { name: /Mở Học|^Học$/ })).toBeNull()
  })

  it('render_ShouldKeepEveryDecorativePictureOutOfTheReadingOrder_WhenAboutIsRendered', () => {
    renderAbout()

    for (const image of document.querySelectorAll('img')) {
      expect(image).toHaveAttribute('alt', '')
    }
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
