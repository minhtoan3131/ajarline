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

const SIZE: Record<Exclude<ShelfKey, 'topics'>, number> = { series: 3, standalone: 3, news: 3 }

const FIRST_SERIES_PATH = seriesApiPath('java-concurrency')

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
  /** Answer for the details of the first Series. */
  details?: StubResponse
}

/** Stubs the requests Home sends. Each block has content unless the test says otherwise. */
function stubHome(answers: HomeAnswers = {}): StubApiServer {
  const api = new StubApiServer()
  for (const key of Object.keys(PATHS) as ShelfKey[]) {
    const answer = answers[key] ?? SOME[key]
    api.on('GET', PATHS[key], ...(Array.isArray(answer) ? answer : [answer]))
  }
  api.on('GET', FIRST_SERIES_PATH, answers.details ?? jsonResponse(200, TWO_MODULES))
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

const START = { name: 'Bắt đầu từ đâu' } as const
const SERIES = { name: 'Muốn học có thứ tự' } as const
const STANDALONE = { name: 'Có một câu hỏi cụ thể' } as const
const TOPICS = { name: 'Muốn đọc quanh một mảng' } as const
const NEWS = { name: 'Muốn biết điều gì đang thay đổi' } as const

describe('HomePage', () => {
  it('render_ShouldShowHeroWithTaglineAndSearchAndNoBlocks_WhenAnswersAreStillLoading', () => {
    vi.stubGlobal('fetch', () => new Promise<Response>(() => {}))

    renderAppRoute('/')

    expect(screen.getByRole('heading', HERO)).toBeInTheDocument()
    expect(
      screen.getByText('Học liệu và tin công nghệ bằng tiếng Việt, giải thích đủ chậm cho người mới.'),
    ).toBeInTheDocument()
    expect(screen.getByRole('search')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Đọc câu chuyện Ajarline' })).toHaveAttribute('href', '/about')
    expect(screen.queryByRole('region', START)).toBeNull()
    expect(screen.queryByRole('status')).toBeNull()
  })

  it('render_ShouldListTheTopicsAsAWayAndLeadToAllTopics_WhenTopicsExist', async () => {
    stubHome()

    renderAppRoute('/')

    const way = await screen.findByRole('region', TOPICS)
    const rows = within(way).getByRole('list', { name: 'Các chủ đề' })
    expect(within(rows).getByRole('link', { name: 'Java' })).toHaveAttribute('href', '/topics/java')
    expect(within(rows).getByRole('link', { name: 'Spring Boot' })).toHaveAttribute('href', '/topics/spring-boot')
    expect(within(rows).getAllByRole('link')).toHaveLength(2)
    expect(within(way).getByRole('link', { name: 'Xem tất cả chủ đề' })).toHaveAttribute('href', '/topics')
    expect(within(screen.getByRole('region', START)).getByText('Bốn cách đọc Ajarline, tùy điều bạn đang cần.')).toBeInTheDocument()
  })

  it('render_ShouldKeepTheHeroFreeOfTopics_WhenTopicsExist', async () => {
    stubHome()

    renderAppRoute('/')

    await screen.findByRole('region', TOPICS)
    const hero = screen.getByRole('region', { name: HERO.name })
    expect(within(hero).queryByRole('link', { name: 'Java' })).toBeNull()
  })

  it('render_ShouldShowEachSeriesWithItsModulesAsAPathAndNoLabel_WhenSeriesExist', async () => {
    stubHome()

    renderAppRoute('/')

    const way = await screen.findByRole('region', SERIES)
    expect(within(way).getByRole('link', { name: 'Java Concurrency' })).toHaveAttribute('href', '/series/java-concurrency')
    const path = await within(way).findByRole('list', { name: 'Các Module của Java Concurrency' })
    expect(within(path).getAllByRole('listitem').map((item) => item.textContent)).toEqual([
      '01Thread cơ bản',
      '02ExecutorService',
    ])
    expect(within(path).getByRole('link', { name: 'ExecutorService' })).toHaveAttribute('href', '/modules/executor')
    expect(within(way).getByText(/^Cập nhật/)).toHaveTextContent('Cập nhật 1 tháng 11, 2026 · 2 Module')
    expect(within(way).getByRole('link', { name: 'Xem tất cả Series' })).toHaveAttribute('href', '/series')
    expect(screen.queryByText(/nổi bật|đề xuất/i)).toBeNull()
  })

  it('render_ShouldShowEverySeriesTheSameWay_WhenThereAreMoreSeries', async () => {
    const second = seriesSummary({ id: 'series-2', slug: 'spring-data', title: 'Spring Data' })
    const api = stubHome({
      series: jsonResponse(200, seriesCollectionResponse([seriesSummary(), second], { size: SIZE.series })),
    })
    api.on('GET', seriesApiPath('spring-data'), FAILURE)

    renderAppRoute('/')

    const rows = await screen.findByRole('list', { name: 'Các Series' })
    expect(within(rows).getByRole('link', { name: 'Java Concurrency' })).toHaveAttribute('href', '/series/java-concurrency')
    expect(within(rows).getByRole('link', { name: 'Spring Data' })).toHaveAttribute('href', '/series/spring-data')
  })

  it('render_ShouldKeepTheSeriesWithoutPathAndWithoutError_WhenSeriesDetailsFail', async () => {
    const api = stubHome({ details: FAILURE })

    renderAppRoute('/')

    const way = await screen.findByRole('region', SERIES)
    await waitForRequests(api, 5)
    expect(within(way).getByRole('link', { name: 'Java Concurrency' })).toBeInTheDocument()
    expect(within(way).queryByRole('list', { name: 'Các Module của Java Concurrency' })).toBeNull()
    expect(screen.queryByRole('alert')).toBeNull()
    expect(screen.getByRole('link', { name: 'Spring Boot 4.1 ra mắt' })).toBeInTheDocument()
  })

  it('render_ShouldShowStandaloneArticlesAndNews_WhenTheyExist', async () => {
    stubHome()

    renderAppRoute('/')

    const standalone = await screen.findByRole('region', STANDALONE)
    expect(within(standalone).getByRole('link', { name: 'Hiểu Protobuf với Java' })).toHaveAttribute(
      'href',
      '/articles/hieu-protobuf',
    )
    expect(within(standalone).getByRole('link', { name: 'Xem tất cả bài độc lập' })).toHaveAttribute(
      'href',
      '/articles?standalone=true',
    )
    const news = screen.getByRole('region', NEWS)
    const newest = within(news).getByRole('list', { name: 'Tin mới đăng' })
    expect(within(newest).getByRole('link', { name: 'Spring Boot 4.1 ra mắt' })).toHaveAttribute('href', '/news/spring-boot-4-1')
    expect(newest).toHaveTextContent('04.11.2026')
    expect(within(news).getByRole('link', { name: 'Xem tất cả tin công nghệ' })).toHaveAttribute('href', '/news')
    expect(within(news).queryByText(/Nguồn/)).toBeNull()
  })

  it.each<[ShelfKey, 'region', { name: string }]>([
    ['series', 'region', SERIES],
    ['standalone', 'region', STANDALONE],
    ['topics', 'region', TOPICS],
    ['news', 'region', NEWS],
  ])('render_ShouldHideBlock_WhenAnswerIsEmpty (%s)', async (key, role, block) => {
    const api = stubHome({ [key]: EMPTY[key] })

    renderAppRoute('/')

    await waitForRequests(api, key === 'series' ? 4 : 5)
    expect(screen.queryByRole(role, block)).toBeNull()
    expect(screen.queryByRole('alert')).toBeNull()
  })

  it('render_ShouldNumberTheWaysInTheOrderTheyShow_WhenOneWayIsEmpty', async () => {
    const api = stubHome({ series: EMPTY.series })

    renderAppRoute('/')

    const standalone = await screen.findByRole('region', STANDALONE)
    await waitForRequests(api, 4)
    expect(within(standalone).getByText('01')).toBeInTheDocument()
    expect(within(screen.getByRole('region', TOPICS)).getByText('02')).toBeInTheDocument()
    expect(within(screen.getByRole('region', NEWS)).getByText('03')).toBeInTheDocument()
    expect(screen.getByText('Ba cách đọc Ajarline, tùy điều bạn đang cần.')).toBeInTheDocument()
  })

  it('render_ShouldShowNoBlock_WhenEveryAnswerIsEmpty', async () => {
    const api = stubHome(EMPTY)

    renderAppRoute('/')

    await waitForRequests(api, 4)
    expect(screen.getByRole('heading', HERO)).toBeInTheDocument()
    expect(screen.getByRole('search')).toBeInTheDocument()
    expect(screen.queryByRole('alert')).toBeNull()
    expect(screen.queryByRole('region', START)).toBeNull()
  })

  it('render_ShouldKeepOtherBlocks_WhenOnlyNewsFails', async () => {
    const api = stubHome({ news: FAILURE })

    renderAppRoute('/')

    const alert = await screen.findByRole('alert')
    await waitForRequests(api, 5)
    expect(screen.getAllByRole('alert')).toHaveLength(1)
    expect(within(alert).getByRole('button', { name: 'Thử lại' })).toBeInTheDocument()
    expect(within(screen.getByRole('region', NEWS)).getByRole('alert')).toBe(alert)
    expect(screen.getByRole('region', SERIES)).toBeInTheDocument()
    expect(screen.getByRole('region', STANDALONE)).toBeInTheDocument()
    expect(screen.getByRole('region', TOPICS)).toBeInTheDocument()
  })

  it('click_ShouldRetryOnlyTheFailedBlock_WhenRetryIsPressed', async () => {
    const api = stubHome({ news: [FAILURE, SOME.news] })
    const user = userEvent.setup()
    renderAppRoute('/')

    await user.click(await screen.findByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByRole('link', { name: 'Spring Boot 4.1 ra mắt' })).toBeInTheDocument()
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
  })

  it('submit_ShouldOpenSearchWithTheWords_WhenSearchIsSent', async () => {
    vi.stubGlobal('fetch', () => new Promise<Response>(() => {}))
    const user = userEvent.setup()
    renderAppRoute('/')

    await user.type(screen.getByRole('searchbox', { name: 'Từ khóa tìm kiếm' }), '  lập trình ')
    await user.click(screen.getByRole('button', { name: 'Tìm kiếm' }))

    expect(screen.getByTestId('location')).toHaveTextContent('/search')
    expect(new URLSearchParams(screen.getByTestId('search').textContent ?? '').get('q')).toBe('lập trình')
  })

  it('submit_ShouldStayOnHome_WhenTheWordsAreBlank', async () => {
    vi.stubGlobal('fetch', () => new Promise<Response>(() => {}))
    const user = userEvent.setup()
    renderAppRoute('/')

    await user.type(screen.getByRole('searchbox', { name: 'Từ khóa tìm kiếm' }), '   ')
    await user.click(screen.getByRole('button', { name: 'Tìm kiếm' }))

    expect(screen.getByTestId('location')).toHaveTextContent(/^\/$/)
  })
})
