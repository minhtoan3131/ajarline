import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'

import { renderAppRoute } from '../app/testsupport/renderAppRoute'
import {
  articleCollectionResponse,
  articleSummary,
  standaloneArticlesPath,
} from '../features/article-browsing/fixture/articleCollectionFixture'
import {
  publicSeries,
  seriesApiPath,
  seriesCollectionApiPath,
  seriesCollectionResponse,
  seriesModuleItem,
  seriesSummary,
} from '../features/learning-navigation/fixture/publicLearningFixture'
import {
  newsCollectionApiPath,
  newsCollectionResponse,
  newsSummary,
} from '../features/news-reading/fixture/publicNewsFixture'
import {
  JAVA_TOPIC_REF,
  SPRING_TOPIC_REF,
  topicDiscovery,
  TOPICS_PATH,
} from '../features/topic-browsing/fixture/publicTopicFixture'
import { jsonResponse, problemResponse, StubApiServer, type StubResponse } from '../shared/api/testsupport/StubApiServer'

type ShelfKey = 'topics' | 'series' | 'standalone' | 'news'

const SIZE: Record<Exclude<ShelfKey, 'topics'>, number> = { series: 1, standalone: 1, news: 2 }

const FEATURED_SERIES_PATH = seriesApiPath('java-concurrency')

const SOME: Record<ShelfKey, StubResponse> = {
  topics: jsonResponse(200, topicDiscovery(JAVA_TOPIC_REF, SPRING_TOPIC_REF)),
  series: jsonResponse(200, seriesCollectionResponse([seriesSummary()], { size: SIZE.series })),
  standalone: jsonResponse(200, articleCollectionResponse([articleSummary()], { size: SIZE.standalone })),
  news: jsonResponse(200, newsCollectionResponse([newsSummary()], { size: SIZE.news })),
}

const EMPTY: Record<ShelfKey, StubResponse> = {
  topics: jsonResponse(200, topicDiscovery()),
  series: jsonResponse(200, seriesCollectionResponse([], { size: SIZE.series })),
  standalone: jsonResponse(200, articleCollectionResponse([], { size: SIZE.standalone })),
  news: jsonResponse(200, newsCollectionResponse([], { size: SIZE.news })),
}

const FAILURE = problemResponse(500, 'INTERNAL_ERROR')

const PATHS: Record<ShelfKey, string> = {
  topics: TOPICS_PATH,
  series: seriesCollectionApiPath(0, SIZE.series),
  standalone: standaloneArticlesPath(0, SIZE.standalone),
  news: newsCollectionApiPath(0, SIZE.news),
}

const TWO_MODULES = publicSeries({
  modules: [
    seriesModuleItem(),
    seriesModuleItem({ id: 'module-2', slug: 'executor', title: 'ExecutorService', position: 2 }),
  ],
})

interface HomeAnswers extends Partial<Record<ShelfKey, StubResponse | StubResponse[]>> {
  /** Answer for the details of the featured Series. */
  featured?: StubResponse
}

/** Stubs the requests Home sends. Each block has content unless the test says otherwise. */
function stubHome(answers: HomeAnswers = {}): StubApiServer {
  const api = new StubApiServer()
  for (const key of Object.keys(PATHS) as ShelfKey[]) {
    const answer = answers[key] ?? SOME[key]
    api.on('GET', PATHS[key], ...(Array.isArray(answer) ? answer : [answer]))
  }
  api.on('GET', FEATURED_SERIES_PATH, answers.featured ?? jsonResponse(200, TWO_MODULES))
  return api.install()
}

/**
 * Waits until the given number of requests were sent, then one more turn of
 * the event loop so their answers are handled. Needed to check that something
 * is absent: there is no element to wait for.
 */
async function waitForRequests(api: StubApiServer, count: number): Promise<void> {
  await waitFor(() => expect(api.requests).toHaveLength(count))
  await new Promise((resolve) => setTimeout(resolve, 0))
}

const HERO = { level: 1, name: /Hiểu một điều\.\s*Rồi đi tiếp từ đó\./ } as const
const ROUTES = { name: 'Các cách bắt đầu học' } as const

describe('HomePage', () => {
  it('render_ShouldShowHeroStoryAndSearchWithoutBlocks_WhenAnswersAreStillLoading', () => {
    vi.stubGlobal('fetch', () => new Promise<Response>(() => {}))

    renderAppRoute('/')

    expect(screen.getByRole('heading', HERO)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /Bắt đầu học/ })).toHaveAttribute('href', '#learn')
    expect(screen.getByRole('search')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Đọc câu chuyện Ajarline ↗' })).toHaveAttribute('href', '/about')
    expect(screen.queryByRole('navigation', ROUTES)).toBeNull()
    expect(screen.queryByRole('heading', { name: 'Java Concurrency' })).toBeNull()
    expect(screen.queryByRole('status')).toBeNull()
  })

  it('render_ShouldFeatureFirstSeriesWithItsModulesWithoutLabel_WhenSeriesExist', async () => {
    stubHome()

    renderAppRoute('/')

    const title = await screen.findByRole('heading', { level: 3, name: 'Java Concurrency' })
    const feature = title.closest('article') as HTMLElement
    expect(within(feature).getByRole('link', { name: 'Mở Series ↗' })).toHaveAttribute('href', '/series/java-concurrency')
    expect(within(feature).getByRole('link', { name: 'Xem tất cả Series ↗' })).toHaveAttribute('href', '/series')
    expect(within(feature).getByRole('link', { name: 'Java' })).toHaveAttribute('href', '/topics/java')
    expect(within(feature).getByText(/^Cập nhật/)).toHaveTextContent('Cập nhật 1 tháng 11, 2026')
    const outline = await screen.findByRole('complementary', { name: 'Các Module trong Series' })
    expect(within(outline).getByText('02 Module')).toBeInTheDocument()
    expect(within(outline).getAllByRole('listitem').map((item) => item.textContent)).toEqual([
      '01Thread cơ bản',
      '02ExecutorService',
    ])
    expect(screen.queryByText(/nổi bật|đề xuất/i)).toBeNull()
  })

  it('render_ShouldKeepFeatureWithoutModulesAndWithoutError_WhenSeriesDetailsFail', async () => {
    const api = stubHome({ featured: FAILURE })

    renderAppRoute('/')

    expect(await screen.findByRole('heading', { level: 3, name: 'Java Concurrency' })).toBeInTheDocument()
    await waitForRequests(api, 5)
    expect(screen.queryByRole('complementary', { name: 'Các Module trong Series' })).toBeNull()
    expect(screen.queryByRole('alert')).toBeNull()
    expect(screen.getByRole('heading', { level: 3, name: /Spring Boot 4\.1/ })).toBeInTheDocument()
  })

  it('render_ShouldShowStandaloneArticleAndTopics_WhenTheyExist', async () => {
    stubHome()

    renderAppRoute('/')

    const standalone = await screen.findByRole('region', { name: 'Bài viết độc lập' })
    expect(within(standalone).getByRole('link', { name: 'Hiểu Protobuf với Java' })).toHaveAttribute(
      'href',
      '/articles/hieu-protobuf',
    )
    expect(
      within(within(standalone).getByRole('list', { name: 'Chủ đề của Hiểu Protobuf với Java' })).getByRole('link', {
        name: 'Java',
      }),
    ).toHaveAttribute('href', '/topics/java')
    expect(within(standalone).getByRole('link', { name: 'Xem tất cả ↗' })).toHaveAttribute(
      'href',
      '/articles?standalone=true',
    )
    const topics = await screen.findByRole('region', { name: 'Khám phá theo Topic' })
    expect(within(topics).getByRole('link', { name: 'Java' })).toHaveAttribute('href', '/topics/java')
    expect(within(topics).getByRole('link', { name: 'Spring Boot' })).toHaveAttribute('href', '/topics/spring-boot')
    expect(within(topics).getByRole('link', { name: 'Xem tất cả chủ đề ↗' })).toHaveAttribute('href', '/topics')
    expect(within(topics).getByRole('link', { name: 'Tìm nội dung ↗' })).toHaveAttribute('href', '/search')
  })

  it('render_ShouldShowNewsTilesWithTopicsAndShortDateButNoSource_WhenNewsExist', async () => {
    const second = newsSummary({ id: 'news-2', slug: 'jdk-26', title: 'JDK 26', topics: [JAVA_TOPIC_REF, SPRING_TOPIC_REF] })
    stubHome({ news: jsonResponse(200, newsCollectionResponse([newsSummary(), second], { size: SIZE.news })) })

    renderAppRoute('/')

    const section = await screen.findByRole('region', { name: 'Những thay đổi đáng để dừng lại.' })
    const tiles = within(section).getAllByRole('article')
    expect(tiles.map((tile) => within(tile).getByRole('heading', { level: 3 }).textContent)).toEqual([
      'Spring Boot 4.1 ra mắt',
      'JDK 26',
    ])
    expect(within(tiles[0]).getByText('04.11.2026')).toBeInTheDocument()
    expect(within(tiles[1]).getByText('Java / Spring Boot')).toBeInTheDocument()
    expect(within(tiles[1]).getByRole('link', { name: 'Đọc tin: JDK 26' })).toHaveAttribute('href', '/news/jdk-26')
    expect(within(section).getByRole('link', { name: 'Xem toàn bộ Tin công nghệ ↗' })).toHaveAttribute('href', '/news')
    expect(within(section).queryByText(/Nguồn/)).toBeNull()
  })

  it('render_ShouldShowThreeRoutesInOrder_WhenEveryLearningBlockHasContent', async () => {
    stubHome()

    renderAppRoute('/')

    await screen.findByRole('region', { name: 'Khám phá theo Topic' })
    const routes = screen.getByRole('navigation', ROUTES)
    expect(within(routes).getAllByRole('link').map((link) => [link.textContent, link.getAttribute('href')])).toEqual([
      ['01Học theo Series↗', '#series'],
      ['02Bài độc lập↗', '#independent'],
      ['03Theo Topic↗', '#topics'],
    ])
  })

  it.each<[Exclude<ShelfKey, 'news'>, string]>([
    ['series', 'Học theo Series'],
    ['standalone', 'Bài độc lập'],
    ['topics', 'Theo Topic'],
  ])('render_ShouldHideBlockAndRoute_WhenAnswerIsEmpty (%s)', async (key, routeName) => {
    const api = stubHome({ [key]: EMPTY[key] })

    renderAppRoute('/')

    await waitForRequests(api, key === 'series' ? 4 : 5)
    expect(within(screen.getByRole('navigation', ROUTES)).queryByText(routeName)).toBeNull()
    expect(screen.queryByRole('alert')).toBeNull()
  })

  it('render_ShouldHideNewsSection_WhenThereIsNoNews', async () => {
    const api = stubHome({ news: EMPTY.news })

    renderAppRoute('/')

    await waitForRequests(api, 5)
    expect(screen.queryByRole('region', { name: 'Những thay đổi đáng để dừng lại.' })).toBeNull()
    expect(screen.getByRole('heading', { level: 3, name: 'Java Concurrency' })).toBeInTheDocument()
  })

  it('render_ShouldShowNoBlockAndNoRoute_WhenEveryAnswerIsEmpty', async () => {
    const api = stubHome(EMPTY)

    renderAppRoute('/')

    await waitForRequests(api, 4)
    expect(screen.getByRole('heading', HERO)).toBeInTheDocument()
    expect(screen.getByRole('search')).toBeInTheDocument()
    expect(screen.queryByRole('navigation', ROUTES)).toBeNull()
    expect(screen.queryByRole('alert')).toBeNull()
    expect(screen.queryByRole('region', { name: 'Bài viết độc lập' })).toBeNull()
    expect(screen.queryByRole('region', { name: 'Những thay đổi đáng để dừng lại.' })).toBeNull()
  })

  it('render_ShouldKeepOtherBlocks_WhenOnlyNewsFails', async () => {
    const api = stubHome({ news: FAILURE })

    renderAppRoute('/')

    const alert = await screen.findByRole('alert')
    await waitForRequests(api, 5)
    expect(screen.getAllByRole('alert')).toHaveLength(1)
    expect(within(alert).getByRole('button', { name: 'Thử lại' })).toBeInTheDocument()
    expect(within(screen.getByRole('region', { name: 'Những thay đổi đáng để dừng lại.' })).getByRole('alert')).toBe(
      alert,
    )
    expect(screen.getByRole('heading', { level: 3, name: 'Java Concurrency' })).toBeInTheDocument()
    expect(screen.getByRole('region', { name: 'Bài viết độc lập' })).toBeInTheDocument()
    expect(screen.getByRole('region', { name: 'Khám phá theo Topic' })).toBeInTheDocument()
  })

  it('click_ShouldRetryOnlyTheFailedBlock_WhenRetryIsPressed', async () => {
    const api = stubHome({ news: [FAILURE, SOME.news] })
    const user = userEvent.setup()
    renderAppRoute('/')

    await user.click(await screen.findByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByRole('heading', { level: 3, name: 'Spring Boot 4.1 ra mắt' })).toBeInTheDocument()
    expect(screen.queryByRole('alert')).toBeNull()
    expect(api.requestsTo('GET', PATHS.news)).toHaveLength(2)
    expect(api.requestsTo('GET', PATHS.series)).toHaveLength(1)
    expect(api.requestsTo('GET', PATHS.standalone)).toHaveLength(1)
    expect(api.requestsTo('GET', PATHS.topics)).toHaveLength(1)
  })

  it('render_ShouldKeepHomeUsable_WhenEveryRequestFails', async () => {
    const api = stubHome({ topics: FAILURE, series: FAILURE, standalone: FAILURE, news: FAILURE })

    renderAppRoute('/')

    await waitFor(() => expect(screen.getAllByRole('alert')).toHaveLength(4))
    await waitForRequests(api, 4)
    expect(screen.getByRole('heading', HERO)).toBeInTheDocument()
    expect(screen.getByRole('search')).toBeInTheDocument()
    expect(screen.queryByRole('navigation', ROUTES)).toBeNull()
  })

  it('submit_ShouldOpenSearchWithTheWords_WhenSearchIsSent', async () => {
    vi.stubGlobal('fetch', () => new Promise<Response>(() => {}))
    const user = userEvent.setup()
    renderAppRoute('/')

    await user.type(screen.getByRole('searchbox', { name: 'Từ khóa tìm kiếm' }), '  lập trình ')
    await user.click(screen.getByRole('button', { name: 'Tìm kiếm →' }))

    expect(screen.getByTestId('location')).toHaveTextContent('/search')
    expect(new URLSearchParams(screen.getByTestId('search').textContent ?? '').get('q')).toBe('lập trình')
  })

  it('submit_ShouldStayOnHome_WhenTheWordsAreBlank', async () => {
    vi.stubGlobal('fetch', () => new Promise<Response>(() => {}))
    const user = userEvent.setup()
    renderAppRoute('/')

    await user.type(screen.getByRole('searchbox', { name: 'Từ khóa tìm kiếm' }), '   ')
    await user.click(screen.getByRole('button', { name: 'Tìm kiếm →' }))

    expect(screen.getByTestId('location')).toHaveTextContent(/^\/$/)
  })
})
