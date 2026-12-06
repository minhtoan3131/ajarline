import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'

import { TOPIC_TEMPLATE_PICTURE } from '../../../shared/assets/illustrations'
import { rasterRef } from '../../../shared/media/mediaRefFixture'
import { JAVA_TOPIC_REF } from '../../topic-browsing/fixture/publicTopicFixture'
import { NewsPicture } from './NewsPicture'

describe('NewsPicture', () => {
  it('render_ShouldShowTheCoverAndKeepItReadable_WhenNewsHasACover', () => {
    const cover = rasterRef()

    const { container } = render(<NewsPicture cover={cover} topics={[JAVA_TOPIC_REF]} />)

    expect(container.querySelector('figure')).not.toHaveAttribute('aria-hidden')
    expect(container.querySelector('img')).toHaveAttribute('src', cover.url)
    expect(container.querySelector('.news-picture-label')).toBeNull()
    expect(screen.getByRole('link', { name: /Lan Anh/ })).toBeInTheDocument()
  })

  it('render_ShouldMakeThePictureFromTheFirstTopic_WhenNewsHasNoCover', () => {
    const { container } = render(<NewsPicture cover={null} topics={[JAVA_TOPIC_REF]} />)

    expect(container.querySelector('figure')).toHaveAttribute('aria-hidden', 'true')
    expect(container.querySelector('img')).toHaveAttribute('src', TOPIC_TEMPLATE_PICTURE)
    expect(container.querySelector('.news-picture-label')).toHaveTextContent('Java')
  })

  it('render_ShouldUseTheGenericLabelAndTemplate_WhenNewsHasNoCoverAndNoTopic', () => {
    const { container } = render(<NewsPicture cover={null} topics={[]} />)

    expect(container.querySelector('img')).toHaveAttribute('src', TOPIC_TEMPLATE_PICTURE)
    expect(container.querySelector('.news-picture-label')).toHaveTextContent('Tin công nghệ')
  })
})
