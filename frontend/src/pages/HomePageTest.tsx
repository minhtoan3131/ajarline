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
  seriesCollectionApiPath,
  seriesCollectionResponse,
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

const SHELF_SIZE = 3

type ShelfKey = 'topics' | 'series' | 'standalone' | 'news'

const SOME: Record<ShelfKey, StubResponse> = {
  topics: jsonResponse(200, topicDiscovery(JAVA_TOPIC_REF, SPRING_TOPIC_REF)),
  series: jsonResponse(200, seriesCollectionResponse([seriesSummary()], { size: SHELF_SIZE })),
  standalone: jsonResponse(200, articleCollectionResponse([articleSummary()], { size: SHELF_SIZE })),
  news: jsonResponse(200, newsCollectionResponse([newsSummary()], { size: SHELF_SIZE })),
}

const EMPTY: Record<ShelfKey, StubResponse> = {
  topics: jsonResponse(200, topicDiscovery()),
  series: jsonResponse(200, seriesCollectionResponse([], { size: SHELF_SIZE })),
  standalone: jsonResponse(200, articleCollectionResponse([], { size: SHELF_SIZE })),
  news: jsonResponse(200, newsCollectionResponse([], { size: SHELF_SIZE })),
}

const FAILURE = problemResponse(500, 'INTERNAL_ERROR')

const PATHS: Record<ShelfKey, string> = {
  topics: TOPICS_PATH,
  series: seriesCollectionApiPath(0, SHELF_SIZE),
  standalone: standaloneArticlesPath(0, SHELF_SIZE),
  news: newsCollectionApiPath(0, SHELF_SIZE),
}

/** Stubs the four requests Home sends. Each shelf has content unless the test says otherwise. */
function stubHome(answers: Partial<Record<ShelfKey, StubResponse | StubResponse[]>> = {}): StubApiServer {
  const api = new StubApiServer()
  for (const key of Object.keys(PATHS) as ShelfKey[]) {
    const answer = answers[key] ?? SOME[key]
    api.on('GET', PATHS[key], ...(Array.isArray(answer) ? answer : [answer]))
  }
  return api.install()
}

/**
 * Waits until all four Home requests were sent, then one more turn of the
 * event loop so their answers are handled. Needed to check that something is
 * absent: there is no element to wait for.
 */
async function waitForHomeRequests(api: StubApiServer): Promise<void> {
  await waitFor(() => expect(api.requests).toHaveLength(4))
  await new Promise((resolve) => setTimeout(resolve, 0))
}

describe('HomePage', () => {
  it('render_ShouldShowIntroAndSearchWithoutShelves_WhenAnswersAreStillLoading', () => {
    vi.stubGlobal('fetch', () => new Promise<Response>(() => {}))

    renderAppRoute('/')

    expect(screen.getByRole('heading', { level: 1, name: 'Ajarline' })).toBeInTheDocument()
    expect(screen.getByRole('search')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Đọc thêm về Ajarline' })).toHaveAttribute('href', '/about')
    expect(screen.queryByRole('list', { name: 'Lối vào' })).toBeNull()
    expect(screen.queryByRole('region', { name: 'Series' })).toBeNull()
    expect(screen.queryByRole('status')).toBeNull()
  })

  it('render_ShouldShowThreeSeriesInApiOrderWithoutLabels_WhenSeriesExist', async () => {
    const items = ['Series một', 'Series hai', 'Series ba'].map((title, index) =>
      seriesSummary({ id: `series-${index}`, slug: `series-${index}`, title }),
    )
    const api = stubHome({
      series: jsonResponse(200, seriesCollectionResponse(items, { size: SHELF_SIZE, hasMore: true })),
    })

    renderAppRoute('/')

    const shelf = await screen.findByRole('region', { name: 'Series' })
    expect(within(shelf).getAllByRole('heading', { level: 3 }).map((heading) => heading.textContent)).toEqual([
      'Series một',
      'Series hai',
      'Series ba',
    ])
    expect(screen.queryByText(/nổi bật|đề xuất/i)).toBeNull()
    expect(api.requestsTo('GET', PATHS.series)).toHaveLength(1)
  })

  it('render_ShouldLinkEachShelfToItsHub_WhenEveryShelfHasContent', async () => {
    stubHome()

    renderAppRoute('/')

    const series = await screen.findByRole('region', { name: 'Series' })
    const standalone = await screen.findByRole('region', { name: 'Bài viết độc lập' })
    const topics = await screen.findByRole('region', { name: 'Chủ đề' })
    const news = await screen.findByRole('region', { name: 'Tin công nghệ' })
    expect(within(series).getByRole('link', { name: 'Xem tất cả Series' })).toHaveAttribute('href', '/series')
    expect(within(standalone).getByRole('link', { name: 'Xem tất cả bài viết' })).toHaveAttribute(
      'href',
      '/articles?standalone=true',
    )
    expect(within(topics).getByRole('link', { name: 'Xem tất cả chủ đề' })).toHaveAttribute('href', '/topics')
    expect(within(news).getByRole('link', { name: 'Xem tất cả tin' })).toHaveAttribute('href', '/news')
  })

  it('render_ShouldListTopicsAsLinksToTopicHome_WhenTopicsExist', async () => {
    stubHome()

    renderAppRoute('/')

    const topics = await screen.findByRole('region', { name: 'Chủ đề' })
    expect(within(topics).getByRole('link', { name: 'Java' })).toHaveAttribute('href', '/topics/java')
    expect(within(topics).getByRole('link', { name: 'Spring Boot' })).toHaveAttribute('href', '/topics/spring-boot')
  })

  it('render_ShouldShowFourEntriesInOrder_WhenEveryShelfHasContent', async () => {
    stubHome()

    renderAppRoute('/')

    await screen.findByRole('region', { name: 'Tin công nghệ' })
    const entries = screen.getByRole('list', { name: 'Lối vào' })
    expect(within(entries).getAllByRole('link').map((link) => link.textContent)).toEqual([
      'Học theo Series',
      'Bài viết độc lập',
      'Chủ đề',
      'Tin công nghệ',
    ])
  })

  it.each<[ShelfKey, string, string]>([
    ['series', 'Series', 'Học theo Series'],
    ['standalone', 'Bài viết độc lập', 'Bài viết độc lập'],
    ['topics', 'Chủ đề', 'Chủ đề'],
    ['news', 'Tin công nghệ', 'Tin công nghệ'],
  ])('render_ShouldHideShelfAndEntry_WhenAnswerIsEmpty (%s)', async (key, shelfName, entryName) => {
    const api = stubHome({ [key]: EMPTY[key] })

    renderAppRoute('/')

    await waitForHomeRequests(api)
    expect(screen.queryByRole('region', { name: shelfName })).toBeNull()
    expect(within(screen.getByRole('list', { name: 'Lối vào' })).queryByRole('link', { name: entryName })).toBeNull()
    expect(screen.queryByRole('alert')).toBeNull()
  })

  it('render_ShouldShowNoShelf_WhenEveryAnswerIsEmpty', async () => {
    const api = stubHome(EMPTY)

    renderAppRoute('/')

    await waitForHomeRequests(api)
    expect(screen.getByRole('heading', { level: 1, name: 'Ajarline' })).toBeInTheDocument()
    expect(screen.getByRole('search')).toBeInTheDocument()
    expect(screen.queryByRole('list', { name: 'Lối vào' })).toBeNull()
    expect(screen.queryByRole('alert')).toBeNull()
    expect(screen.queryByRole('region', { name: 'Series' })).toBeNull()
    expect(screen.queryByRole('region', { name: 'Tin công nghệ' })).toBeNull()
  })

  it('render_ShouldKeepOtherShelves_WhenOnlyNewsFails', async () => {
    const api = stubHome({ news: FAILURE })

    renderAppRoute('/')

    const alert = await screen.findByRole('alert')
    await waitForHomeRequests(api)
    expect(screen.getAllByRole('alert')).toHaveLength(1)
    expect(within(alert).getByRole('button', { name: 'Thử lại' })).toBeInTheDocument()
    expect(within(screen.getByRole('region', { name: 'Tin công nghệ' })).getByRole('alert')).toBe(alert)
    expect(screen.getByRole('region', { name: 'Series' })).toBeInTheDocument()
    expect(screen.getByRole('region', { name: 'Bài viết độc lập' })).toBeInTheDocument()
    expect(screen.getByRole('region', { name: 'Chủ đề' })).toBeInTheDocument()
    const entries = screen.getByRole('list', { name: 'Lối vào' })
    expect(within(entries).queryByRole('link', { name: 'Tin công nghệ' })).toBeNull()
  })

  it('click_ShouldRetryOnlyTheFailedShelf_WhenRetryIsPressed', async () => {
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
    await waitForHomeRequests(api)
    expect(screen.getByRole('heading', { level: 1, name: 'Ajarline' })).toBeInTheDocument()
    expect(screen.getByRole('search')).toBeInTheDocument()
    expect(screen.queryByRole('list', { name: 'Lối vào' })).toBeNull()
  })

  it('navigate_ShouldOpenSeriesIndex_WhenEntryIsClicked', async () => {
    const api = stubHome()
    api.on('GET', seriesCollectionApiPath(0), jsonResponse(200, seriesCollectionResponse([seriesSummary()])))
    const user = userEvent.setup()
    renderAppRoute('/')

    const entries = await screen.findByRole('list', { name: 'Lối vào' })
    await user.click(within(entries).getByRole('link', { name: 'Học theo Series' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Series' })).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/series')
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
