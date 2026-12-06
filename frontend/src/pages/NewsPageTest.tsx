import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { renderAppRoute } from '../app/testsupport/renderAppRoute'
import { EDITORIAL_PROFILE } from '../shared/content/editorialProfile'
import {
  newsApiPath,
  newsCollectionApiPath,
  newsCollectionResponse,
  newsSummary,
  publicNews,
} from '../features/news-reading/fixture/publicNewsFixture'
import { jsonResponse, problemResponse, StubApiServer } from '../shared/api/testsupport/StubApiServer'
import { rasterRef } from '../shared/media/mediaRefFixture'

const NEWS_PATH = newsApiPath('spring-boot-4-1')
/** The newest other News: the current item comes back among them and is left out. */
const OTHERS_PATH = newsCollectionApiPath(0, 4)

function stubNews(body: unknown, others: unknown[] = []): StubApiServer {
  return new StubApiServer()
    .on('GET', NEWS_PATH, jsonResponse(200, body))
    .on('GET', OTHERS_PATH, jsonResponse(200, newsCollectionResponse(others as never[])))
    .install()
}

describe('NewsPage', () => {
  it('render_ShouldShowLoadingFirst_WhenNewsIsRequested', () => {
    stubNews(publicNews())

    renderAppRoute('/news/spring-boot-4-1')

    expect(screen.getByRole('status')).toHaveTextContent('Đang tải tin…')
  })

  it('render_ShouldShowNewsWithSourceAndAttribution_WhenSlugIsPublic', async () => {
    const api = stubNews(publicNews())

    renderAppRoute('/news/spring-boot-4-1')

    expect(await screen.findByRole('heading', { level: 1, name: 'Spring Boot 4.1 ra mắt' })).toBeInTheDocument()
    expect(screen.getByText('Bản phát hành mới có nhiều thay đổi.')).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 2, name: 'Điểm mới' })).toBeInTheDocument()
    expect(screen.getByText(EDITORIAL_PROFILE.displayName)).toBeInTheDocument()
    expect(document.body).not.toHaveTextContent(EDITORIAL_PROFILE.shortBio)
    const chips = screen.getByRole('list', { name: 'Chủ đề của tin' })
    expect(within(chips).getByRole('link', { name: 'Java' })).toHaveAttribute('href', '/topics/java')
    const source = screen.getByRole('region', { name: 'Nguồn gốc' })
    expect(within(source).getByRole('link', { name: 'Spring Blog (mở trong tab mới)' })).toHaveAttribute(
      'target',
      '_blank',
    )
    expect(api.requestsTo('GET', NEWS_PATH)).toHaveLength(1)
  })

  it('render_ShouldLinkBackToNewsIndex_WhenNewsIsShown', async () => {
    stubNews(publicNews())

    renderAppRoute('/news/spring-boot-4-1')

    const back = await screen.findByRole('navigation', { name: 'Về danh sách tin' })
    expect(within(back).getByRole('link', { name: 'Tin công nghệ' })).toHaveAttribute('href', '/news')
    expect(screen.queryByRole('navigation', { name: 'Đường dẫn điều hướng' })).toBeNull()
  })

  it('render_ShouldShowPublishDayInVietnamTime_WhenNewsIsShown', async () => {
    stubNews(publicNews({ publishedAt: '2026-11-03T20:00:00Z' }))

    renderAppRoute('/news/spring-boot-4-1')

    const line = await screen.findByText(/^Đăng/)
    expect(line).toHaveTextContent('Đăng Thứ Tư, 04.11.2026')
    expect(line.querySelector('time')).toHaveAttribute('dateTime', '2026-11-03T20:00:00Z')
  })

  it('render_ShouldShowTopicsOnceAboveTitle_WhenNewsHasTopics', async () => {
    stubNews(publicNews())

    renderAppRoute('/news/spring-boot-4-1')

    const title = await screen.findByRole('heading', { level: 1, name: 'Spring Boot 4.1 ra mắt' })
    const tags = screen.getByRole('list', { name: 'Chủ đề của tin' })
    expect(tags.compareDocumentPosition(title) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
    const source = screen.getByRole('region', { name: 'Nguồn gốc' })
    expect(within(source).getByRole('link', { name: 'Java' })).toHaveAttribute('href', '/topics/java')
    expect(screen.queryByRole('region', { name: 'Chủ đề liên quan' })).toBeNull()
  })

  it('render_ShouldListNewestOtherNewsWithoutCurrent_WhenCollectionLoads', async () => {
    const current = newsSummary()
    const others = [1, 2, 3].map((index) =>
      newsSummary({
        id: `0000000${index}-0000-4000-8000-000000000000`,
        slug: `tin-khac-${index}`,
        title: `Tin khác ${index}`,
        topics: [],
      }),
    )
    stubNews(publicNews(), [others[0], current, others[1], others[2]])

    renderAppRoute('/news/spring-boot-4-1')

    const list = await screen.findByRole('list', { name: 'Các tin mới khác' })
    expect(within(list).getAllByRole('heading', { level: 3 }).map((heading) => heading.textContent)).toEqual([
      'Tin khác 1',
      'Tin khác 2',
      'Tin khác 3',
    ])
    expect(within(list).getByRole('link', { name: 'Tin khác 2' })).toHaveAttribute('href', '/news/tin-khac-2')
    const section = screen.getByRole('region', { name: 'Tin mới khác' })
    expect(within(section).getByRole('link', { name: 'Xem tất cả tin công nghệ' })).toHaveAttribute('href', '/news')
  })

  it('render_ShouldKeepOnlyLinkToNewsHome_WhenOtherNewsFail', async () => {
    new StubApiServer()
      .on('GET', NEWS_PATH, jsonResponse(200, publicNews()))
      .on('GET', OTHERS_PATH, problemResponse(500, 'INTERNAL_ERROR'))
      .install()

    renderAppRoute('/news/spring-boot-4-1')

    const section = await screen.findByRole('region', { name: 'Tin mới khác' })
    expect(within(section).getByRole('link', { name: 'Xem tất cả tin công nghệ' })).toBeInTheDocument()
    expect(screen.queryByRole('list', { name: 'Các tin mới khác' })).toBeNull()
    expect(screen.queryByRole('alert')).toBeNull()
  })

  it('render_ShouldNotShowRelatedTopics_WhenNewsHasNoTopic', async () => {
    stubNews(publicNews({ topics: [] }))

    renderAppRoute('/news/spring-boot-4-1')

    await screen.findByRole('heading', { level: 1, name: 'Spring Boot 4.1 ra mắt' })
    expect(screen.queryByRole('list', { name: 'Chủ đề của tin' })).toBeNull()
  })

  it('render_ShouldShowUpdatedDate_WhenUpdatedOnAnotherDay', async () => {
    stubNews(publicNews({ updatedAt: '2026-11-06T02:00:00Z' }))

    renderAppRoute('/news/spring-boot-4-1')

    expect(await screen.findByText(/^Cập nhật/)).toHaveTextContent('Cập nhật Thứ Sáu, 06.11.2026')
  })

  it('render_ShouldNotShowUpdatedDate_WhenUpdatedOnSameDay', async () => {
    stubNews(publicNews())

    renderAppRoute('/news/spring-boot-4-1')

    await screen.findByRole('heading', { level: 1, name: 'Spring Boot 4.1 ra mắt' })
    expect(screen.queryByText(/Cập nhật/)).toBeNull()
  })

  it('render_ShouldKeepAttributionOutOfSourceBlockAndLinkSourceInHeader_WhenNewsIsShown', async () => {
    stubNews(publicNews())

    renderAppRoute('/news/spring-boot-4-1')

    const source = await screen.findByRole('region', { name: 'Nguồn gốc' })
    expect(within(source).queryByText(EDITORIAL_PROFILE.displayName)).toBeNull()
    expect(source).not.toHaveTextContent(EDITORIAL_PROFILE.responsibilityLabel)
    const headerLine = screen.getByText(/^Theo/)
    expect(headerLine).toHaveTextContent('Theo Spring Blog')
    expect(within(headerLine).getByRole('link', { name: 'Spring Blog (mở trong tab mới)' })).toHaveAttribute(
      'href',
      'https://spring.io/blog/spring-boot-4-1',
    )
    expect(within(source).getByRole('link', { name: 'Đọc bản gốc (mở trong tab mới)' })).toBeInTheDocument()
  })

  it('render_ShouldPlaceSourceBlockAfterBody_WhenNewsIsShown', async () => {
    stubNews(publicNews())

    renderAppRoute('/news/spring-boot-4-1')

    const title = await screen.findByRole('heading', { level: 1, name: 'Spring Boot 4.1 ra mắt' })
    const body = screen.getByRole('heading', { level: 2, name: 'Điểm mới' })
    const source = screen.getByRole('region', { name: 'Nguồn gốc' })
    expect(title.compareDocumentPosition(body) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
    expect(body.compareDocumentPosition(source) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy()
  })

  it('render_ShouldSayItIsNewsAndShowNoLearningArea_WhenNewsIsShown', async () => {
    stubNews(publicNews())

    renderAppRoute('/news/spring-boot-4-1')

    await screen.findByRole('heading', { level: 1, name: 'Spring Boot 4.1 ra mắt' })
    const back = screen.getByRole('navigation', { name: 'Về danh sách tin' })
    expect(within(back).getByRole('link', { name: 'Tin công nghệ' })).toBeInTheDocument()
    expect(screen.queryByRole('navigation', { name: 'Vị trí trong lộ trình học' })).toBeNull()
    expect(screen.queryByRole('navigation', { name: 'Bài trước và bài sau' })).toBeNull()
  })

  it('render_ShouldShowBodyAndNoSourceLink_WhenSourceUrlIsUnsafe', async () => {
    stubNews(publicNews({ source: { name: 'Spring Blog', url: 'javascript:alert(1)', publishedAt: null } }))

    renderAppRoute('/news/spring-boot-4-1')

    expect(await screen.findByRole('heading', { level: 2, name: 'Điểm mới' })).toBeInTheDocument()
    const source = screen.getByRole('region', { name: 'Nguồn gốc' })
    expect(screen.queryByRole('link', { name: /Spring Blog|Đọc bản gốc/ })).toBeNull()
    expect(within(source).getByText('Spring Blog')).toBeInTheDocument()
    expect(source).not.toHaveTextContent('javascript')
    expect(within(source).queryByText(/Nguồn đăng/)).toBeNull()
  })

  it('render_ShouldOpenBodyExternalLinkInNewTab_WhenBodyHasExternalLink', async () => {
    stubNews(publicNews({ bodyMarkdown: 'Xem [tài liệu](https://example.com/docs) thêm.' }))

    renderAppRoute('/news/spring-boot-4-1')

    const link = await screen.findByRole('link', { name: 'tài liệu (mở trong tab mới)' })
    expect(link).toHaveAttribute('target', '_blank')
    expect(link).toHaveAttribute('rel', 'noopener noreferrer external')
  })

  it('render_ShouldShowGenericNotFound_WhenNewsIsNotPublic', async () => {
    new StubApiServer().on('GET', newsApiPath('an-di'), problemResponse(404, 'CONTENT_NOT_FOUND')).install()

    renderAppRoute('/news/an-di')

    expect(await screen.findByText('Nội dung này không khả dụng hoặc không tồn tại.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Thử lại' })).toBeNull()
  })

  it('retry_ShouldLoadNews_WhenTechnicalErrorIsFollowedBySuccess', async () => {
    new StubApiServer()
      .on('GET', NEWS_PATH, problemResponse(500, 'INTERNAL_ERROR'), jsonResponse(200, publicNews()))
      .on('GET', OTHERS_PATH, jsonResponse(200, newsCollectionResponse([])))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/news/spring-boot-4-1')
    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải được tin')
    expect(screen.getByRole('heading', { level: 1, name: 'Không tải được tin' })).toBeInTheDocument()
    expect(screen.queryByText('Nội dung này không khả dụng hoặc không tồn tại.')).toBeNull()

    await user.click(screen.getByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Spring Boot 4.1 ra mắt' })).toBeInTheDocument()
  })

  it('render_ShouldShowFigureWithCaption_WhenBodyHasALibraryImage', async () => {
    const photo = rasterRef()
    stubNews(
      publicNews({
        bodyMarkdown: `![Sơ đồ luồng](media:${photo.id} "Hình 1. Luồng đăng nhập")`,
        media: { [photo.id]: photo },
      }),
    )

    renderAppRoute('/news/spring-boot-4-1')

    const image = await screen.findByRole('img', { name: 'Sơ đồ luồng' })
    expect(image).toHaveAttribute('src', photo.url)
    expect(image.closest('figure')).toHaveTextContent('Hình 1. Luồng đăng nhập')
  })
})
