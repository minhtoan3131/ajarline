import { render } from '@testing-library/react'
import { describe, expect, it } from 'vitest'

import { topicPicture } from '../assets/illustrations'
import { svgRef } from '../media/mediaRefFixture'
import { TopicPicture } from './TopicPicture'

describe('TopicPicture', () => {
  it('render_ShouldShowThePictureOfTheTopic_WhenTopicHasOne', () => {
    const picture = svgRef()

    const { container } = render(<TopicPicture sizes="240px" topic={{ slug: 'java', picture }} />)

    const image = container.querySelector('img')
    expect(image).toHaveAttribute('src', picture.url)
    expect(image).toHaveAttribute('alt', '')
  })

  it('render_ShouldShowTheFixedDrawingOfTheSlug_WhenTopicHasNoPicture', () => {
    const { container } = render(<TopicPicture sizes="240px" topic={{ slug: 'java', picture: null }} />)

    expect(container.querySelector('img')).toHaveAttribute('src', topicPicture('java'))
  })

  it.each([undefined, { slug: 'chu-de-chua-co-hinh', picture: null }])(
    'render_ShouldShowTheSharedTemplateInItsBox_WhenThereIsNoPictureAtAll (%j)',
    (topic) => {
      const { container } = render(<TopicPicture height={240} sizes="240px" topic={topic} width={240} />)

      const image = container.querySelector('img')
      expect(image).toHaveAttribute('src', topicPicture(''))
      expect(image).toHaveAttribute('width', '240')
      expect(image).toHaveAttribute('height', '240')
    },
  )

  it('render_ShouldLoadAtOnce_WhenPictureIsEager', () => {
    const { container } = render(<TopicPicture eager sizes="240px" topic={undefined} />)

    expect(container.querySelector('img')).toHaveAttribute('loading', 'eager')
  })
})
