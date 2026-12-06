import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { renderAppRoute } from '../app/testsupport/renderAppRoute'
import { EDITORIAL_PROFILE } from '../shared/content/editorialProfile'
import {
  contentItem,
  JAVA_TOPIC_REF,
  publicTopic,
  SPRING_TOPIC_REF,
  topicContentPath,
  topicContentResponse,
  topicPath,
} from '../features/topic-browsing/fixture/publicTopicFixture'
import { jsonResponse, problemResponse, StubApiServer } from '../shared/api/testsupport/StubApiServer'
import { rasterRef } from '../shared/media/mediaRefFixture'

const ARTICLE_PATH = '/api/v1/articles/hieu-protobuf'

// Shape of the real public response, including fields the page ignores.
const PUBLIC_ARTICLE = {
  id: '0f8fad5b-d9cb-469f-a165-70867728950e',
  type: 'article',
  slug: 'hieu-protobuf',
  title: 'Hiểu Protobuf với Java',
  summary: 'Tóm tắt bài viết.',
  bodyMarkdown: '## Mở đầu\n\nNội dung bài.',
  media: {},
  topics: [],
  series: null,
  module: null,
  previousArticle: null,
  nextArticle: null,
  publishedAt: '2026-11-01T02:00:00Z',
  updatedAt: '2026-11-01T02:00:00Z',
}

describe('ArticlePage', () => {
  it('render_ShouldShowLoadingFirst_WhenArticleIsRequested', () => {
    // Given
    new StubApiServer().on('GET', ARTICLE_PATH, jsonResponse(200, PUBLIC_ARTICLE)).install()

    // When
    renderAppRoute('/articles/hieu-protobuf')

    // Then
    expect(screen.getByRole('status')).toHaveTextContent('Đang tải bài viết…')
  })

  it('render_ShouldShowArticleWithAttribution_WhenSlugIsPublic', async () => {
    // Given
    const api = new StubApiServer().on('GET', ARTICLE_PATH, jsonResponse(200, PUBLIC_ARTICLE)).install()

    // When
    renderAppRoute('/articles/hieu-protobuf')

    // Then
    expect(await screen.findByRole('heading', { level: 1, name: 'Hiểu Protobuf với Java' })).toBeInTheDocument()
    expect(screen.getByText('Tóm tắt bài viết.')).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 2, name: 'Mở đầu' })).toBeInTheDocument()
    expect(screen.getByText(EDITORIAL_PROFILE.displayName)).toBeInTheDocument()
    expect(document.body).not.toHaveTextContent(EDITORIAL_PROFILE.shortBio)
    expect(api.requests.map((request) => request.path)).toEqual([ARTICLE_PATH])
  })

  it('render_ShouldNotShowHierarchyOrAdminLinks_WhenArticleIsStandalone', async () => {
    // Given
    new StubApiServer().on('GET', ARTICLE_PATH, jsonResponse(200, PUBLIC_ARTICLE)).install()

    // When
    renderAppRoute('/articles/hieu-protobuf')
    await screen.findByRole('heading', { level: 1, name: 'Hiểu Protobuf với Java' })

    // Then
    // The header has the main navigation; a standalone Article itself has none.
    expect(within(screen.getByRole('article')).queryByRole('navigation')).toBeNull()
    expect(screen.queryByRole('link', { name: /quản trị|admin|đăng nhập/i })).toBeNull()
  })

  it('render_ShouldShowGenericNotFound_WhenArticleIsNotPublic', async () => {
    // Given
    new StubApiServer().on('GET', ARTICLE_PATH, problemResponse(404, 'CONTENT_NOT_FOUND')).install()

    // When
    renderAppRoute('/articles/hieu-protobuf')

    // Then
    expect(await screen.findByText('Nội dung này không khả dụng hoặc không tồn tại.')).toBeInTheDocument()
    expect(screen.queryByText(/nháp|draft|unpublish|gỡ/i)).toBeNull()
  })

  it('retry_ShouldLoadArticle_WhenTechnicalErrorIsFollowedBySuccess', async () => {
    // Given
    new StubApiServer()
      .on('GET', ARTICLE_PATH, problemResponse(500, 'INTERNAL_ERROR'), jsonResponse(200, PUBLIC_ARTICLE))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/articles/hieu-protobuf')
    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải được bài viết')
    expect(screen.queryByText('Nội dung này không khả dụng hoặc không tồn tại.')).toBeNull()

    // When
    await user.click(screen.getByRole('button', { name: 'Thử lại' }))

    // Then
    expect(await screen.findByRole('heading', { level: 1, name: 'Hiểu Protobuf với Java' })).toBeInTheDocument()
  })

  it('render_ShouldLinkTopicsToTopicHome_WhenArticleHasTopics', async () => {
    new StubApiServer()
      .on('GET', ARTICLE_PATH, jsonResponse(200, { ...PUBLIC_ARTICLE, topics: [JAVA_TOPIC_REF, SPRING_TOPIC_REF] }))
      .install()

    renderAppRoute('/articles/hieu-protobuf')

    const chips = await screen.findByRole('list', { name: 'Chủ đề của bài viết' })
    const links = within(chips).getAllByRole('link')
    expect(links.map((link) => link.textContent)).toEqual(['Java', 'Spring Boot'])
    expect(links[1]).toHaveAttribute('href', '/topics/spring-boot')
  })

  it('render_ShouldNotShowTopicList_WhenArticleHasNoTopics', async () => {
    new StubApiServer().on('GET', ARTICLE_PATH, jsonResponse(200, PUBLIC_ARTICLE)).install()

    renderAppRoute('/articles/hieu-protobuf')
    await screen.findByRole('heading', { level: 1, name: 'Hiểu Protobuf với Java' })

    expect(screen.queryByRole('list', { name: 'Chủ đề của bài viết' })).toBeNull()
  })

  it('navigate_ShouldOpenTopicHome_WhenTopicChipIsClicked', async () => {
    new StubApiServer()
      .on('GET', ARTICLE_PATH, jsonResponse(200, { ...PUBLIC_ARTICLE, topics: [JAVA_TOPIC_REF] }))
      .on('GET', topicPath('java'), jsonResponse(200, publicTopic()))
      .on('GET', topicContentPath('java', 0), jsonResponse(200, topicContentResponse([contentItem()])))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/articles/hieu-protobuf')
    const chips = await screen.findByRole('list', { name: 'Chủ đề của bài viết' })

    await user.click(within(chips).getByRole('link', { name: 'Java' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Java' })).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/topics/java')
  })

  it('render_ShouldShowTocLinkedToHeadingIds_WhenBodyHasH2AndH3', async () => {
    const body = '## Giới thiệu\n\nMột.\n\n### Cài đặt\n\nHai.\n\n## Kết luận\n\nBa.'
    new StubApiServer()
      .on('GET', ARTICLE_PATH, jsonResponse(200, { ...PUBLIC_ARTICLE, bodyMarkdown: body }))
      .install()

    renderAppRoute('/articles/hieu-protobuf')

    const toc = await screen.findByRole('navigation', { name: 'Mục lục bài viết' })
    const links = within(toc).getAllByRole('link')
    expect(links.map((link) => link.textContent)).toEqual(['Giới thiệu', 'Cài đặt', 'Kết luận'])
    for (const link of links) {
      const target = document.getElementById(link.getAttribute('href')?.slice(1) ?? '')
      expect(target).not.toBeNull()
      expect(target).toHaveTextContent(link.textContent ?? '')
    }
  })

  it('toc_ShouldFoldBehindButtonAndMarkOneSection_WhenBodyHasHeadings', async () => {
    const user = userEvent.setup()
    const body = '## Giới thiệu\n\nMột.\n\n## Kết luận\n\nBa.'
    new StubApiServer()
      .on('GET', ARTICLE_PATH, jsonResponse(200, { ...PUBLIC_ARTICLE, bodyMarkdown: body }))
      .install()

    renderAppRoute('/articles/hieu-protobuf')

    const toc = await screen.findByRole('navigation', { name: 'Mục lục bài viết' })
    const toggle = within(toc).getByRole('button', { name: /Đang đọc/ })
    expect(toggle).toHaveAttribute('aria-expanded', 'false')
    await user.click(toggle)
    expect(toggle).toHaveAttribute('aria-expanded', 'true')
    const current = within(toc)
      .getAllByRole('link')
      .filter((link) => link.getAttribute('aria-current') === 'location')
    expect(current).toHaveLength(1)
  })

  it.each([
    ['no heading', 'Chỉ có đoạn văn.'],
    ['only h1 and h4', '# Một\n\n#### Bốn\n\nChữ.'],
  ])('render_ShouldShowNoToc_WhenBodyHas (%s)', async (_label, body) => {
    new StubApiServer()
      .on('GET', ARTICLE_PATH, jsonResponse(200, { ...PUBLIC_ARTICLE, bodyMarkdown: body }))
      .install()

    renderAppRoute('/articles/hieu-protobuf')

    await screen.findByRole('heading', { level: 1, name: 'Hiểu Protobuf với Java' })
    expect(screen.queryByRole('navigation', { name: 'Mục lục bài viết' })).toBeNull()
  })

  it('render_ShouldUseFullWidth_WhenArticleFinishesLoading', async () => {
    new StubApiServer().on('GET', ARTICLE_PATH, jsonResponse(200, PUBLIC_ARTICLE)).install()

    renderAppRoute('/articles/hieu-protobuf')

    expect(screen.getByRole('main').firstElementChild).toHaveClass('reader-page-article')
    await screen.findByRole('heading', { level: 1, name: 'Hiểu Protobuf với Java' })
    expect(screen.getByRole('main').firstElementChild).toHaveClass('reader-page-full')
  })

  it('render_ShouldShowTypeLabelTopicsAndUpdateDate_WhenArticleWasUpdated', async () => {
    new StubApiServer()
      .on(
        'GET',
        ARTICLE_PATH,
        jsonResponse(200, {
          ...PUBLIC_ARTICLE,
          topics: [JAVA_TOPIC_REF, SPRING_TOPIC_REF],
          updatedAt: '2026-11-10T02:00:00Z',
        }),
      )
      .install()

    renderAppRoute('/articles/hieu-protobuf')
    await screen.findByRole('heading', { level: 1, name: 'Hiểu Protobuf với Java' })

    expect(screen.getByText('Bài viết độc lập', { selector: '.kicker' })).toBeInTheDocument()
    const chips = screen.getByRole('list', { name: 'Chủ đề của bài viết' })
    expect(within(chips).getAllByRole('link').map((link) => link.textContent)).toEqual(['Java', 'Spring Boot'])
    expect(screen.getByRole('main')).toHaveTextContent(/Xuất bản\s*01\.11\.2026/)
    expect(screen.getByRole('main')).toHaveTextContent(/Cập nhật\s*10\.11\.2026/)
    const slip = screen.getByRole('complementary', { name: 'Thông tin bài viết' })
    expect(slip).toHaveTextContent(`${EDITORIAL_PROFILE.responsibilityLabel}${EDITORIAL_PROFILE.displayName}`)
  })

  it('render_ShouldShowFigureWithCaption_WhenBodyHasALibraryImage', async () => {
    const photo = rasterRef()
    const body = `![Sơ đồ luồng](media:${photo.id} "Hình 1. Luồng đăng nhập")`
    new StubApiServer()
      .on('GET', ARTICLE_PATH, jsonResponse(200, { ...PUBLIC_ARTICLE, bodyMarkdown: body, media: { [photo.id]: photo } }))
      .install()

    renderAppRoute('/articles/hieu-protobuf')

    const image = await screen.findByRole('img', { name: 'Sơ đồ luồng' })
    expect(image).toHaveAttribute('src', photo.url)
    expect(image.closest('figure')).toHaveTextContent('Hình 1. Luồng đăng nhập')
  })
})
