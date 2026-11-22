import { render, screen, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'

import { ReaderBreadcrumb, type BreadcrumbItem } from './ReaderBreadcrumb'

const ITEMS: BreadcrumbItem[] = [
  { label: 'Series', path: '/series' },
  { label: 'Java Concurrency', path: '/series/java-concurrency' },
]

function renderBreadcrumb(items: BreadcrumbItem[]) {
  return render(
    <MemoryRouter>
      <ReaderBreadcrumb items={items} />
    </MemoryRouter>,
  )
}

describe('ReaderBreadcrumb', () => {
  it('render_ShouldLinkEveryItemExceptTheLast_WhenItemsAreGiven', () => {
    renderBreadcrumb(ITEMS)

    const nav = screen.getByRole('navigation', { name: 'Đường dẫn điều hướng' })
    expect(within(nav).getAllByRole('link').map((link) => link.getAttribute('href'))).toEqual(['/series'])
  })

  it('render_ShouldMarkTheLastItemAsCurrentPage_WhenItemsAreGiven', () => {
    renderBreadcrumb(ITEMS)

    const current = screen.getByText('Java Concurrency')
    expect(current).toHaveAttribute('aria-current', 'page')
    expect(current.closest('a')).toBeNull()
  })

  it('render_ShouldDrawNothing_WhenItemsAreEmpty', () => {
    renderBreadcrumb([])

    expect(screen.queryByRole('navigation')).toBeNull()
  })

  it('render_ShouldUseGivenLabel_WhenLabelIsGiven', () => {
    render(
      <MemoryRouter>
        <ReaderBreadcrumb items={ITEMS} label="Vị trí trong lộ trình học" />
      </MemoryRouter>,
    )

    expect(screen.getByRole('navigation', { name: 'Vị trí trong lộ trình học' })).toBeInTheDocument()
  })

  it('render_ShouldShowNoteInsideTheNavigation_WhenNoteIsGiven', () => {
    render(
      <MemoryRouter>
        <ReaderBreadcrumb items={ITEMS} note="Module 3 · Bài 2" />
      </MemoryRouter>,
    )

    const nav = screen.getByRole('navigation', { name: 'Đường dẫn điều hướng' })
    expect(within(nav).getByText('Module 3 · Bài 2')).toBeInTheDocument()
  })
})
