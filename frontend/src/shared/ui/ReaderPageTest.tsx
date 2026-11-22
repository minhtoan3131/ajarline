import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'

import { ReaderPage, type ReaderPageWidth } from './ReaderPage'

describe('ReaderPage', () => {
  it.each<[ReaderPageWidth, string]>([
    ['hub', 'reader-page-hub'],
    ['reading', 'reader-page-reading'],
    ['article', 'reader-page-article'],
    ['full', 'reader-page-full'],
  ])('render_ShouldUseWidthClass_WhenWidthIs (%s)', (width, className) => {
    render(
      <ReaderPage width={width}>
        <p>Nội dung</p>
      </ReaderPage>,
    )

    expect(screen.getByText('Nội dung').parentElement).toHaveClass('reader-page', className)
  })
})
