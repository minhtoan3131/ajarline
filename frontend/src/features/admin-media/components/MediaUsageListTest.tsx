import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { describe, expect, it } from 'vitest'

import { contentIndexPath } from '../../admin-content/contentRoutes'
import { NO_FILTER } from '../../admin-content/model/contentIndexQuery'
import type { MediaUsage } from '../types'
import { MediaUsageList } from './MediaUsageList'

const COVER_USAGE: MediaUsage = { kind: 'COVER', contentId: 'content-1', topicId: null, title: 'Học Spring Boot' }
const TOPIC_USAGE: MediaUsage = { kind: 'TOPIC_PICTURE', contentId: null, topicId: 'topic-1', title: 'Java' }

function renderList(usages: MediaUsage[]) {
  render(
    <MemoryRouter>
      <MediaUsageList usages={usages} />
    </MemoryRouter>,
  )
}

describe('MediaUsageList', () => {
  it('render_ShouldLinkACoverToTheContentListFilteredByItsTitle_WhenImageIsACover', () => {
    renderList([COVER_USAGE])

    const link = screen.getByRole('link', { name: 'Học Spring Boot' })
    expect(link).toHaveAttribute(
      'href',
      contentIndexPath({ ...NO_FILTER, types: ['series', 'news'], q: 'Học Spring Boot' }),
    )
    expect(screen.getByText('Bìa')).toBeInTheDocument()
  })

  it('render_ShouldLinkATopicPictureToTheTopicList_WhenImageIsATopicPicture', () => {
    renderList([TOPIC_USAGE])

    expect(screen.getByRole('link', { name: 'Java' })).toHaveAttribute('href', '/admin/topics')
    expect(screen.getByText('Hình Chủ đề')).toBeInTheDocument()
  })

  it('render_ShouldListEveryPlace_WhenTwoPlacesUseTheImage', () => {
    renderList([COVER_USAGE, TOPIC_USAGE])

    expect(screen.getAllByRole('listitem')).toHaveLength(2)
  })

  it('render_ShouldLinkAnImageInATextToTheContentListFilteredByItsTitle_WhenImageIsInTheBodyOfAContent', () => {
    renderList([{ kind: 'BODY', contentId: 'content-2', topicId: null, title: 'Một bài viết' }])

    expect(screen.getByRole('link', { name: 'Một bài viết' })).toHaveAttribute(
      'href',
      contentIndexPath({ ...NO_FILTER, q: 'Một bài viết' }),
    )
    expect(screen.getByText('Trong bài')).toBeInTheDocument()
  })

  it('render_ShouldSayThereIsNoUse_WhenThereAreNoUsages', () => {
    renderList([])

    expect(screen.getByText('Chưa có chỗ nào dùng ảnh này.')).toBeInTheDocument()
  })
})
