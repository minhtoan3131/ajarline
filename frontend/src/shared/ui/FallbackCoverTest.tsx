import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'

import { topicPicture } from '../assets/illustrations'
import { rasterRef, svgRef } from '../media/mediaRefFixture'
import { FallbackCover } from './FallbackCover'

describe('FallbackCover', () => {
  it('render_ShouldShowTheCoverAsDecorationWithItsCredit_WhenContentHasACover', () => {
    const cover = rasterRef()

    const { container } = render(<FallbackCover cover={cover} topic={{ slug: 'java', picture: svgRef() }} />)

    const image = container.querySelector('.cover--photo img')
    expect(image).toHaveAttribute('src', cover.url)
    expect(image).toHaveAttribute('alt', '')
    expect(screen.getByRole('link', { name: /Lan Anh/ })).toHaveAttribute('href', 'https://example.com/lan-anh')
    expect(container.querySelector('.cover--fallback')).toBeNull()
  })

  it('render_ShouldShowThePictureOfTheFirstTopic_WhenThereIsNoCover', () => {
    const picture = svgRef()

    const { container } = render(<FallbackCover cover={null} topic={{ slug: 'java', picture }} />)

    const image = container.querySelector('.cover--fallback img')
    expect(image).toHaveAttribute('src', picture.url)
    expect(image).toHaveAttribute('alt', '')
  })

  it('render_ShouldShowTheDrawnPictureOfTheSlug_WhenTopicHasNoPicture', () => {
    const { container } = render(<FallbackCover cover={null} topic={{ slug: 'java', picture: null }} />)

    expect(container.querySelector('img')).toHaveAttribute('src', topicPicture('java'))
  })

  it.each([undefined, { slug: 'chu-de-chua-co-hinh', picture: null }])(
    'render_ShouldShowTheSharedTemplate_WhenThereIsNoDrawnPicture (%j)',
    (topic) => {
      const { container } = render(<FallbackCover cover={null} topic={topic} />)

      expect(container.querySelector('img')).toHaveAttribute('src', topicPicture(''))
    },
  )

  it('render_ShouldKeepTheLabelsOnTheCover_WhenChildrenAreGiven', () => {
    render(
      <FallbackCover cover={rasterRef()} topic={undefined}>
        <span>Java</span>
      </FallbackCover>,
    )

    expect(screen.getByText('Java')).toBeInTheDocument()
  })
})
