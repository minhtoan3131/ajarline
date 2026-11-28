import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'

import { topicPicture } from '../assets/illustrations'
import { FallbackCover } from './FallbackCover'

describe('FallbackCover', () => {
  it('render_ShouldShowTheTopicPictureAsDecoration_WhenTopicHasItsOwnPicture', () => {
    const { container } = render(<FallbackCover topicSlug="java" />)

    const picture = container.querySelector('img')
    expect(picture).toHaveAttribute('src', topicPicture('java'))
    expect(picture).toHaveAttribute('alt', '')
  })

  it.each([undefined, 'chu-de-chua-co-hinh'])(
    'render_ShouldShowTheSharedTemplate_WhenThereIsNoDrawnPicture (%s)',
    (slug) => {
      const { container } = render(<FallbackCover topicSlug={slug} />)

      expect(container.querySelector('img')).toHaveAttribute('src', topicPicture(''))
    },
  )

  it('render_ShouldKeepTheLabelsOnTheCover_WhenChildrenAreGiven', () => {
    render(
      <FallbackCover topicSlug="java">
        <span>Java</span>
      </FallbackCover>,
    )

    expect(screen.getByText('Java')).toBeInTheDocument()
  })
})
