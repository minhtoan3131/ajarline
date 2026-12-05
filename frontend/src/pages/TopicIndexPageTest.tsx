import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { renderAppRoute } from '../app/testsupport/renderAppRoute'
import {
  contentItem,
  JAVA_TOPIC_REF,
  SPRING_TOPIC_REF,
  topicContentPath,
  topicContentResponse,
  topicDiscovery,
  TOPICS_PATH,
} from '../features/topic-browsing/fixture/publicTopicFixture'
import type { PublicTopicRef } from '../features/topic-browsing/model/publicTopic'
import { jsonResponse, problemResponse, StubApiServer } from '../shared/api/testsupport/StubApiServer'

const DOCKER_TOPIC_REF: PublicTopicRef = { id: 'topic-docker', slug: 'docker', name: 'Đóng gói', picture: null }

function topicNames(): string[] {
  const list = screen.getByRole('list', { name: 'Các chủ đề' })
  return within(list)
    .getAllByRole('heading', { level: 3 })
    .map((heading) => heading.textContent ?? '')
}

describe('TopicIndexPage', () => {
  it('render_ShouldKeepIntroAndShowLoading_WhenTopicsAreRequested', () => {
    // Given
    new StubApiServer().on('GET', TOPICS_PATH, jsonResponse(200, topicDiscovery(JAVA_TOPIC_REF))).install()

    // When
    renderAppRoute('/topics')

    // Then
    expect(screen.getByRole('heading', { level: 1, name: 'Chủ đề công nghệ' })).toBeInTheDocument()
    expect(screen.getByRole('status')).toHaveTextContent('Đang tải danh sách chủ đề…')
    expect(screen.queryByRole('searchbox', { name: 'Tìm tên chủ đề' })).toBeNull()
  })

  it('render_ShouldKeepIntroAndOfferRetry_WhenServerFails', async () => {
    new StubApiServer().on('GET', TOPICS_PATH, problemResponse(500, 'INTERNAL_ERROR')).install()

    renderAppRoute('/topics')

    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải được danh sách chủ đề')
    expect(screen.getByRole('heading', { level: 1, name: 'Chủ đề công nghệ' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Thử lại' })).toBeInTheDocument()
  })

  it('render_ShouldListTopicsInServerOrderWithCount_WhenTopicsArePublic', async () => {
    // Given: not alphabetical on purpose, so a client-side sort would fail
    const api = new StubApiServer()
      .on('GET', TOPICS_PATH, jsonResponse(200, topicDiscovery(SPRING_TOPIC_REF, JAVA_TOPIC_REF)))
      .install()

    // When
    renderAppRoute('/topics')

    // Then
    await screen.findByRole('list', { name: 'Các chủ đề' })
    expect(topicNames()).toEqual(['Spring Boot', 'Java'])
    expect(screen.getByRole('link', { name: 'Spring Boot' })).toHaveAttribute('href', '/topics/spring-boot')
    expect(screen.getByRole('link', { name: 'Java' })).toHaveAttribute('href', '/topics/java')
    expect(screen.getByText('2 chủ đề, xếp theo A–Z')).toBeInTheDocument()
    expect(api.requests.map((request) => request.path)).toEqual([TOPICS_PATH])
  })

  it('render_ShouldShowEmptyMessageWithoutSearch_WhenNoTopicIsPublic', async () => {
    // Given
    new StubApiServer().on('GET', TOPICS_PATH, jsonResponse(200, topicDiscovery())).install()

    // When
    renderAppRoute('/topics')

    // Then
    expect(await screen.findByText('Chưa có chủ đề nào có nội dung công khai.')).toBeInTheDocument()
    expect(screen.queryByRole('list', { name: 'Các chủ đề' })).toBeNull()
    expect(screen.queryByRole('searchbox', { name: 'Tìm tên chủ đề' })).toBeNull()
  })

  it('filter_ShouldKeepMatchingTopicsAndCount_WhenNameIsTypedWithoutMarks', async () => {
    // Given
    new StubApiServer()
      .on('GET', TOPICS_PATH, jsonResponse(200, topicDiscovery(DOCKER_TOPIC_REF, JAVA_TOPIC_REF, SPRING_TOPIC_REF)))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/topics')
    const search = await screen.findByRole('searchbox', { name: 'Tìm tên chủ đề' })

    // When
    await user.type(search, 'dong goi')

    // Then
    expect(topicNames()).toEqual(['Đóng gói'])
    expect(screen.getByText('1 / 3 chủ đề khớp "dong goi", xếp theo A–Z')).toBeInTheDocument()
  })

  it('filter_ShouldOfferReset_WhenNoTopicMatches', async () => {
    // Given
    new StubApiServer()
      .on('GET', TOPICS_PATH, jsonResponse(200, topicDiscovery(JAVA_TOPIC_REF, SPRING_TOPIC_REF)))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/topics')
    const search = await screen.findByRole('searchbox', { name: 'Tìm tên chủ đề' })
    await user.type(search, 'kafka')
    expect(screen.getByRole('status')).toHaveTextContent('Chưa thấy chủ đề phù hợp')

    // When
    await user.click(screen.getByRole('button', { name: 'Xem tất cả chủ đề' }))

    // Then
    expect(search).toHaveValue('')
    expect(search).toHaveFocus()
    expect(topicNames()).toEqual(['Java', 'Spring Boot'])
    expect(screen.queryByText('Chưa thấy chủ đề phù hợp')).toBeNull()
  })

  it('filter_ShouldShowAllTopics_WhenSearchIsCleared', async () => {
    new StubApiServer()
      .on('GET', TOPICS_PATH, jsonResponse(200, topicDiscovery(JAVA_TOPIC_REF, SPRING_TOPIC_REF)))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/topics')
    const search = await screen.findByRole('searchbox', { name: 'Tìm tên chủ đề' })
    await user.type(search, 'java')

    await user.click(screen.getByRole('button', { name: 'Xóa tìm kiếm' }))

    expect(search).toHaveValue('')
    expect(topicNames()).toEqual(['Java', 'Spring Boot'])
    expect(screen.queryByRole('button', { name: 'Xóa tìm kiếm' })).toBeNull()
  })

  it('retry_ShouldLoadTopics_WhenTechnicalErrorIsFollowedBySuccess', async () => {
    // Given
    new StubApiServer()
      .on('GET', TOPICS_PATH, problemResponse(500, 'INTERNAL_ERROR'), jsonResponse(200, topicDiscovery(JAVA_TOPIC_REF)))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/topics')
    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải được danh sách chủ đề')

    // When
    await user.click(screen.getByRole('button', { name: 'Thử lại' }))

    // Then
    expect(await screen.findByRole('link', { name: 'Java' })).toHaveAttribute('href', '/topics/java')
  })

  it('peek_ShouldShowContentByKindAndAskOnlyOnce_WhenQuickLookOpens', async () => {
    // Given
    const api = new StubApiServer()
      .on('GET', TOPICS_PATH, jsonResponse(200, topicDiscovery(JAVA_TOPIC_REF, SPRING_TOPIC_REF)))
      .on(
        'GET',
        topicContentPath('java', 0),
        jsonResponse(
          200,
          topicContentResponse([
            contentItem(),
            contentItem({ id: 'news-1', type: 'news', slug: 'jdk-25', title: 'JDK 25 phát hành' }),
          ]),
        ),
      )
      .install()
    const user = userEvent.setup()
    renderAppRoute('/topics')

    // When
    await user.click(await screen.findByRole('button', { name: 'Xem nhanh nội dung của Java' }))

    // Then
    const peek = screen.getByRole('region', { name: 'Xem nhanh: Java' })
    expect(await within(peek).findByRole('link', { name: /Hiểu Protobuf với Java/ })).toHaveAttribute(
      'href',
      '/articles/hieu-protobuf',
    )
    expect(within(peek).getAllByRole('heading', { level: 4 }).map((heading) => heading.textContent)).toEqual([
      'Bài viết',
      'Tin công nghệ',
    ])
    expect(within(peek).getByRole('link', { name: 'Mở chủ đề' })).toHaveAttribute('href', '/topics/java')
    expect(api.requestsTo('GET', topicContentPath('java', 0))).toHaveLength(1)
  })

  it('peek_ShouldCloseAndReturnFocus_WhenEscapeIsPressed', async () => {
    new StubApiServer()
      .on('GET', TOPICS_PATH, jsonResponse(200, topicDiscovery(JAVA_TOPIC_REF)))
      .on('GET', topicContentPath('java', 0), jsonResponse(200, topicContentResponse([contentItem()])))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/topics')
    const button = await screen.findByRole('button', { name: 'Xem nhanh nội dung của Java' })
    await user.click(button)

    await user.keyboard('{Escape}')

    expect(screen.queryByRole('region', { name: 'Xem nhanh: Java' })).toBeNull()
    expect(button).toHaveFocus()
    expect(button).toHaveAttribute('aria-expanded', 'false')
  })

  it('peek_ShouldLoadAgain_WhenFailedQuickLookIsRetried', async () => {
    new StubApiServer()
      .on('GET', TOPICS_PATH, jsonResponse(200, topicDiscovery(JAVA_TOPIC_REF)))
      .on(
        'GET',
        topicContentPath('java', 0),
        problemResponse(500, 'INTERNAL_ERROR'),
        jsonResponse(200, topicContentResponse([contentItem()])),
      )
      .install()
    const user = userEvent.setup()
    renderAppRoute('/topics')
    await user.click(await screen.findByRole('button', { name: 'Xem nhanh nội dung của Java' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải được nội dung của chủ đề này.')

    await user.click(screen.getByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByRole('link', { name: /Hiểu Protobuf với Java/ })).toBeInTheDocument()
  })

  it('render_ShouldLinkToSearch_WhenPageOpens', () => {
    new StubApiServer().on('GET', TOPICS_PATH, jsonResponse(200, topicDiscovery(JAVA_TOPIC_REF))).install()

    renderAppRoute('/topics')

    expect(screen.getByRole('link', { name: 'Tìm theo từ khóa' })).toHaveAttribute('href', '/search')
  })
})
