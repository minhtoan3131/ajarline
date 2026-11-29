import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { renderAppRoute } from '../app/testsupport/renderAppRoute'
import {
  publicSeries,
  seriesApiPath,
} from '../features/learning-navigation/fixture/publicLearningFixture'
import {
  contentItem,
  JAVA_TOPIC_REF,
  publicTopic,
  SPRING_TOPIC_REF,
  topicContentPath,
  topicContentResponse,
  topicDiscovery,
  topicPath,
  TOPICS_PATH,
} from '../features/topic-browsing/fixture/publicTopicFixture'
import type { TopicContentItem } from '../features/topic-browsing/model/publicTopic'
import {
  jsonResponse,
  problemResponse,
  StubApiServer,
  type StubResponse,
} from '../shared/api/testsupport/StubApiServer'

const ZONES = ['series', 'module,article', 'news'] as const
type ZoneTypes = (typeof ZONES)[number]

function onePage(...items: TopicContentItem[]): StubResponse {
  return jsonResponse(200, topicContentResponse(items))
}

/** The items a server filtered by one zone would send. */
function itemsOf(types: ZoneTypes, items: TopicContentItem[]): TopicContentItem[] {
  return items.filter((item) => types.split(',').includes(item.type))
}

/** Stubs the Topic and the first page of each of its three zones. */
function stubJavaTopic(...items: TopicContentItem[]): StubApiServer {
  const api = new StubApiServer().on('GET', topicPath('java'), jsonResponse(200, publicTopic()))
  for (const types of ZONES) {
    api.on('GET', topicContentPath('java', 0, types), onePage(...itemsOf(types, items)))
  }
  return api
}

const SERIES_ITEM = contentItem({
  id: 'series-1',
  type: 'series',
  slug: 'java-concurrency',
  title: 'Java Concurrency',
  summary: 'Học xử lý đồng thời trong Java.',
})

const NEWS_ITEM = contentItem({
  id: 'news-1',
  type: 'news',
  slug: 'spring-boot-4-1',
  title: 'Spring Boot 4.1 ra mắt',
  summary: 'Tin ngắn.',
  publishedAt: '2026-10-05T03:00:00Z',
})

describe('TopicHomePage', () => {
  it('render_ShouldShowLoadingFirst_WhenTopicIsRequested', () => {
    stubJavaTopic(contentItem()).install()

    renderAppRoute('/topics/java')

    expect(screen.getByRole('status')).toHaveTextContent('Đang tải chủ đề…')
  })

  it('render_ShouldAskEachZoneOnItsOwn_WhenTopicIsOpened', async () => {
    const api = stubJavaTopic(contentItem()).install()

    renderAppRoute('/topics/java')

    expect(await screen.findByRole('link', { name: 'Hiểu Protobuf với Java' })).toBeInTheDocument()
    expect(api.requests.map((request) => request.path).sort()).toEqual(
      [topicPath('java'), ...ZONES.map((types) => topicContentPath('java', 0, types))].sort(),
    )
  })

  it('render_ShouldShowTopicAndStandaloneArticles_WhenTopicIsPublic', async () => {
    stubJavaTopic(contentItem()).install()

    renderAppRoute('/topics/java')

    expect(await screen.findByRole('heading', { level: 1, name: 'Java' })).toBeInTheDocument()
    expect(screen.getByText('Ngôn ngữ và nền tảng Java.')).toBeInTheDocument()
    const zone = await screen.findByRole('region', { name: 'Bài viết độc lập' })
    expect(within(zone).getByRole('link', { name: 'Hiểu Protobuf với Java' })).toHaveAttribute(
      'href',
      '/articles/hieu-protobuf',
    )
    expect(within(zone).getByText('Tóm tắt bài viết.')).toBeInTheDocument()
    expect(screen.queryByRole('region', { name: 'Series' })).toBeNull()
    expect(screen.queryByRole('region', { name: 'Tin công nghệ' })).toBeNull()
    expect(screen.queryByRole('button', { name: /Xem thêm/ })).toBeNull()
  })

  it('render_ShouldShowBreadcrumbToTopicIndex_WhenTopicIsPublic', async () => {
    stubJavaTopic(contentItem()).install()

    renderAppRoute('/topics/java')

    const path = await screen.findByRole('navigation', { name: 'Đường dẫn điều hướng' })
    expect(within(path).getByRole('link', { name: 'Trang chủ' })).toHaveAttribute('href', '/')
    expect(within(path).getByRole('link', { name: 'Chủ đề' })).toHaveAttribute('href', '/topics')
    expect(within(path).getByText('Java')).toHaveAttribute('aria-current', 'page')
  })

  it('render_ShouldPointOnlyToPresentZones_WhenTopicMixesTypes', async () => {
    stubJavaTopic(SERIES_ITEM, contentItem()).install()

    renderAppRoute('/topics/java')

    const ways = await screen.findByRole('navigation', { name: 'Đọc theo cách nào' })
    await within(ways).findByRole('link', { name: /Đọc một bài/ })
    const links = within(ways).getAllByRole('link')
    expect(links.map((link) => link.getAttribute('href'))).toEqual(['#topic-zone-series', '#topic-zone-standalone'])
    for (const link of links) {
      expect(document.getElementById((link.getAttribute('href') ?? '').slice(1))).not.toBeNull()
    }
  })

  it('render_ShouldLinkNewsWithDate_WhenTopicHasNews', async () => {
    stubJavaTopic(NEWS_ITEM).install()

    renderAppRoute('/topics/java')

    const zone = await screen.findByRole('region', { name: 'Tin công nghệ' })
    expect(await within(zone).findByRole('link', { name: 'Spring Boot 4.1 ra mắt' })).toHaveAttribute(
      'href',
      '/news/spring-boot-4-1',
    )
    expect(within(zone).getByText('05')).toBeInTheDocument()
    expect(within(zone).getByText('th10')).toBeInTheDocument()
    expect(within(zone).getByRole('link', { name: 'Tất cả Tin công nghệ' })).toHaveAttribute('href', '/news')
  })

  it('render_ShouldShowOnlyOtherTopics_WhenItemHasSeveralTopics', async () => {
    stubJavaTopic(contentItem({ topics: [JAVA_TOPIC_REF, SPRING_TOPIC_REF] })).install()

    renderAppRoute('/topics/java')

    const chips = await screen.findByRole('list', { name: 'Chủ đề khác của Hiểu Protobuf với Java' })
    const links = within(chips).getAllByRole('link')
    expect(links.map((link) => link.textContent)).toEqual(['Spring Boot'])
    expect(links[0]).toHaveAttribute('href', '/topics/spring-boot')
  })

  it('render_ShouldShowNoTopicChips_WhenItemHasOnlyThisTopic', async () => {
    stubJavaTopic(contentItem({ topics: [JAVA_TOPIC_REF] })).install()

    renderAppRoute('/topics/java')

    await screen.findByRole('link', { name: 'Hiểu Protobuf với Java' })
    expect(screen.queryByRole('list', { name: 'Chủ đề khác của Hiểu Protobuf với Java' })).toBeNull()
  })

  it('render_ShouldGatherModulesUnderTheirSeries_WhenContentIsInASeries', async () => {
    const series = { id: 'series-1', slug: 'java-concurrency', title: 'Java Concurrency' }
    const moduleRef = { id: 'module-1', slug: 'thread-co-ban', title: 'Thread cơ bản', position: 1 }
    stubJavaTopic(
      contentItem({
        id: 'module-1',
        type: 'module',
        slug: 'thread-co-ban',
        title: 'Thread cơ bản',
        context: { series, module: null },
      }),
      contentItem({ context: { series, module: moduleRef } }),
    ).install()

    renderAppRoute('/topics/java')

    const zone = await screen.findByRole('region', { name: 'Trong Series' })
    expect(within(zone).getByRole('link', { name: 'Java Concurrency' })).toHaveAttribute(
      'href',
      '/series/java-concurrency',
    )
    expect(within(zone).getByRole('link', { name: 'Thread cơ bản' })).toHaveAttribute('href', '/modules/thread-co-ban')
    expect(within(zone).getByText('Module Thread cơ bản')).toBeInTheDocument()
  })

  it('render_ShouldKeepOtherZones_WhenOneZoneFails', async () => {
    new StubApiServer()
      .on('GET', topicPath('java'), jsonResponse(200, publicTopic()))
      .on('GET', topicContentPath('java', 0, 'series'), onePage())
      .on('GET', topicContentPath('java', 0, 'module,article'), onePage(contentItem()))
      .on('GET', topicContentPath('java', 0, 'news'), problemResponse(500, 'INTERNAL_ERROR'), onePage(NEWS_ITEM))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/topics/java')
    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải được tin của chủ đề này.')
    expect(screen.getByRole('link', { name: 'Hiểu Protobuf với Java' })).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByRole('link', { name: 'Spring Boot 4.1 ra mắt' })).toBeInTheDocument()
  })

  it('more_ShouldAddNextPageAndKeepItems_WhenMoreIsClicked', async () => {
    const next = contentItem({ id: 'article-2', slug: 'hieu-grpc', title: 'Hiểu gRPC' })
    new StubApiServer()
      .on('GET', topicPath('java'), jsonResponse(200, publicTopic()))
      .on('GET', topicContentPath('java', 0, 'series'), onePage())
      .on(
        'GET',
        topicContentPath('java', 0, 'module,article'),
        jsonResponse(200, topicContentResponse([contentItem()], { hasMore: true })),
      )
      .on('GET', topicContentPath('java', 1, 'module,article'), problemResponse(500, 'INTERNAL_ERROR'), onePage(next))
      .on('GET', topicContentPath('java', 0, 'news'), onePage())
      .install()
    const user = userEvent.setup()
    renderAppRoute('/topics/java')

    await user.click(await screen.findByRole('button', { name: 'Xem thêm Module và bài viết' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải được phần tiếp theo.')
    expect(screen.getByRole('link', { name: 'Hiểu Protobuf với Java' })).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByRole('link', { name: 'Hiểu gRPC' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Hiểu Protobuf với Java' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /Xem thêm/ })).toBeNull()
  })

  it('render_ShouldSayThereIsNothing_WhenEveryZoneIsEmpty', async () => {
    stubJavaTopic().install()

    renderAppRoute('/topics/java')

    expect(await screen.findByText('Chủ đề này chưa có nội dung công khai.')).toBeInTheDocument()
    expect(screen.queryByRole('navigation', { name: 'Đọc theo cách nào' })).toBeNull()
  })

  it('render_ShouldOfferWaysOn_WhenTopicIsPublic', async () => {
    stubJavaTopic(contentItem()).install()

    renderAppRoute('/topics/java')

    const outro = await screen.findByRole('region', { name: 'Đi tiếp từ chủ đề này' })
    expect(within(outro).getByRole('link', { name: 'Tất cả chủ đề' })).toHaveAttribute('href', '/topics')
    expect(within(outro).getByRole('link', { name: 'Tìm theo từ khóa' })).toHaveAttribute('href', '/search')
  })

  it('render_ShouldShowGenericNotFound_WhenTopicIsNotPublic', async () => {
    new StubApiServer()
      .on('GET', topicPath('an-di'), problemResponse(404, 'CONTENT_NOT_FOUND'))
      .on('GET', topicContentPath('an-di', 0, 'series'), problemResponse(404, 'CONTENT_NOT_FOUND'))
      .on('GET', topicContentPath('an-di', 0, 'module,article'), problemResponse(404, 'CONTENT_NOT_FOUND'))
      .on('GET', topicContentPath('an-di', 0, 'news'), problemResponse(404, 'CONTENT_NOT_FOUND'))
      .install()

    renderAppRoute('/topics/an-di')

    expect(await screen.findByText('Nội dung này không khả dụng hoặc không tồn tại.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Thử lại' })).toBeNull()
  })

  it('retry_ShouldLoadTopic_WhenTechnicalErrorIsFollowedBySuccess', async () => {
    const api = new StubApiServer().on(
      'GET',
      topicPath('java'),
      problemResponse(500, 'INTERNAL_ERROR'),
      jsonResponse(200, publicTopic()),
    )
    for (const types of ZONES) {
      api.on('GET', topicContentPath('java', 0, types), onePage(...itemsOf(types, [contentItem()])))
    }
    api.install()
    const user = userEvent.setup()
    renderAppRoute('/topics/java')
    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải được chủ đề')

    await user.click(screen.getByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Java' })).toBeInTheDocument()
  })

  it('navigate_ShouldOpenTopicHome_WhenTopicIsClickedInIndex', async () => {
    stubJavaTopic(contentItem())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicDiscovery(JAVA_TOPIC_REF)))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/topics')
    const list = await screen.findByRole('list', { name: 'Các chủ đề' })

    await user.click(within(list).getByRole('link', { name: 'Java' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Java' })).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/topics/java')
    // The header keeps the Topics area marked while a Topic Home is open.
    const header = screen.getByRole('navigation', { name: 'Điều hướng chính' })
    expect(within(header).getByRole('link', { name: 'Chủ đề' })).toHaveAttribute('aria-current', 'page')
  })

  it('navigate_ShouldOpenArticle_WhenArticleIsClicked', async () => {
    stubJavaTopic(contentItem())
      .on(
        'GET',
        '/api/v1/articles/hieu-protobuf',
        jsonResponse(200, {
          id: '9d4f2a61-7c3e-4b85-a0d2-6e1f8c5b3a47',
          type: 'article',
          slug: 'hieu-protobuf',
          title: 'Hiểu Protobuf với Java',
          summary: 'Tóm tắt bài viết.',
          bodyMarkdown: 'Nội dung bài.',
          topics: [JAVA_TOPIC_REF],
          series: null,
          module: null,
          previousArticle: null,
          nextArticle: null,
          publishedAt: '2026-11-01T02:00:00Z',
          updatedAt: '2026-11-01T02:00:00Z',
        }),
      )
      .install()
    const user = userEvent.setup()
    renderAppRoute('/topics/java')

    await user.click(await screen.findByRole('link', { name: 'Hiểu Protobuf với Java' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Hiểu Protobuf với Java' })).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/articles/hieu-protobuf')
  })

  it('navigate_ShouldOpenSeries_WhenSeriesItemIsClicked', async () => {
    stubJavaTopic(SERIES_ITEM)
      .on('GET', seriesApiPath('java-concurrency'), jsonResponse(200, publicSeries()))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/topics/java')

    await user.click(await screen.findByRole('link', { name: 'Java Concurrency' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Java Concurrency' })).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/series/java-concurrency')
  })
})
