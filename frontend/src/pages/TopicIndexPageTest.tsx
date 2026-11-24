import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { renderAppRoute } from '../app/testsupport/renderAppRoute'
import {
  JAVA_TOPIC_REF,
  SPRING_TOPIC_REF,
  topicDiscovery,
  TOPICS_PATH,
} from '../features/topic-browsing/fixture/publicTopicFixture'
import type { PublicTopicRef } from '../features/topic-browsing/model/publicTopic'
import { jsonResponse, problemResponse, StubApiServer } from '../shared/api/testsupport/StubApiServer'

const DOCKER_TOPIC_REF: PublicTopicRef = { id: 'topic-docker', slug: 'docker', name: 'Đóng gói' }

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

    const items = () => within(screen.getByRole('list', { name: 'Các chủ đề' })).getAllByRole('listitem')
    expect(items().map((item) => item.className.match(/is-(wide|narrow|full)/)?.[1])).toEqual(['wide', 'narrow', 'full'])

    // When
    await user.type(search, 'dong goi')

    // Then: the only match takes the full row
    expect(topicNames()).toEqual(['Đóng gói'])
    expect(screen.getByText('1 chủ đề, xếp theo A–Z')).toBeInTheDocument()
    expect(items()[0]).toHaveClass('is-full')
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

  it('render_ShouldLinkToSearch_WhenPageOpens', () => {
    new StubApiServer().on('GET', TOPICS_PATH, jsonResponse(200, topicDiscovery(JAVA_TOPIC_REF))).install()

    renderAppRoute('/topics')

    expect(screen.getByRole('link', { name: 'Tìm theo từ khóa' })).toHaveAttribute('href', '/search')
  })
})
