import { act, fireEvent, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

import { renderAppRoute } from '../app/testsupport/renderAppRoute'
import { searchApiPath, searchResponse } from '../features/search/fixture/searchFixture'
import {
  contentItem,
  JAVA_TOPIC_REF,
  topicDiscovery,
  TOPICS_PATH,
} from '../features/topic-browsing/fixture/publicTopicFixture'
import { jsonResponse, problemResponse, StubApiServer } from '../shared/api/testsupport/StubApiServer'

const SEARCHBOX = { name: 'Từ khóa tìm kiếm' }

/** The search requests a fetch spy saw. The page may also ask for the Topics to browse. */
function searchCalls(fetchSpy: ReturnType<typeof vi.fn>): string[] {
  return fetchSpy.mock.calls.map(([url]) => String(url)).filter((url) => url.includes('/search'))
}

describe('SearchPage', () => {
  const scrollIntoView = vi.fn()

  // jsdom cannot scroll, so the tests only watch what the page asks for.
  beforeEach(() => {
    scrollIntoView.mockClear()
    vi.stubGlobal('scrollTo', vi.fn())
    Object.defineProperty(Element.prototype, 'scrollIntoView', { configurable: true, value: scrollIntoView })
  })

  afterEach(() => {
    Reflect.deleteProperty(Element.prototype, 'scrollIntoView')
  })

  it('render_ShouldShowTheFormAndSendNothing_WhenThereIsNoQuery', () => {
    const fetchSpy = vi.fn()
    vi.stubGlobal('fetch', fetchSpy)

    renderAppRoute('/search')

    expect(screen.getByRole('searchbox', SEARCHBOX)).toHaveValue('')
    expect(screen.queryByText('Chưa tìm thấy kết quả phù hợp.')).toBeNull()
    expect(searchCalls(fetchSpy)).toEqual([])
  })

  it('render_ShouldNotSearch_WhenTheQueryIsOnlySpaces', () => {
    const fetchSpy = vi.fn()
    vi.stubGlobal('fetch', fetchSpy)

    renderAppRoute('/search?q=%20%20')

    expect(screen.getByRole('searchbox', SEARCHBOX)).toHaveValue('')
    expect(searchCalls(fetchSpy)).toEqual([])
  })

  it('render_ShouldShowResultsWithTypeContextAndTopics_WhenTheServerFindsItems', async () => {
    const article = contentItem({
      title: 'Hiểu Protobuf với Java',
      summary: 'Tóm tắt bài viết.',
      context: {
        series: { id: 's1', slug: 'java-concurrency', title: 'Java Concurrency' },
        module: { id: 'm1', slug: 'thread-co-ban', title: 'Thread cơ bản', position: 1 },
      },
    })
    const news = contentItem({
      id: 'news-1',
      type: 'news',
      slug: 'spring-boot-4-1',
      title: 'Spring Boot 4.1 ra mắt',
      topics: [JAVA_TOPIC_REF],
    })
    new StubApiServer().on('GET', searchApiPath('java'), jsonResponse(200, searchResponse([article, news]))).install()

    renderAppRoute('/search?q=java')

    expect(await screen.findByRole('heading', { level: 2, name: 'Kết quả cho “java”' })).toBeInTheDocument()
    const list = screen.getByRole('list', { name: 'Kết quả tìm kiếm' })
    const entries = Array.from(list.children) as HTMLElement[]
    expect(entries).toHaveLength(2)
    expect(within(entries[0]).getByText('Bài viết')).toBeInTheDocument()
    expect(within(entries[0]).getByRole('link', { name: 'Hiểu Protobuf với Java' })).toHaveAttribute(
      'href',
      '/articles/hieu-protobuf',
    )
    expect(within(entries[0]).getByText('Trong')).toBeInTheDocument()
    expect(within(entries[0]).getByRole('link', { name: 'Java Concurrency' })).toHaveAttribute(
      'href',
      '/series/java-concurrency',
    )
    expect(within(entries[0]).getByRole('link', { name: 'Thread cơ bản' })).toHaveAttribute(
      'href',
      '/modules/thread-co-ban',
    )
    expect(within(entries[0]).getByRole('link', { name: 'Java' })).toHaveAttribute('href', '/topics/java')
    expect(entries[0]).toHaveTextContent('01.11.2026')
    expect(within(entries[1]).getByText('Tin công nghệ')).toBeInTheDocument()
    expect(within(entries[1]).getByText('Xuất bản')).toBeInTheDocument()
    expect(screen.queryByText(/\d+ kết quả/)).toBeNull()
    expect(screen.queryByRole('combobox', { name: 'Sắp xếp' })).toBeNull()
    expect(screen.getByText('Đã hiển thị tất cả kết quả phù hợp.')).toBeInTheDocument()
    expect(within(entries[1]).getByRole('link', { name: 'Spring Boot 4.1 ra mắt' })).toHaveAttribute(
      'href',
      '/news/spring-boot-4-1',
    )
  })

  it('render_ShouldShowHonestNoResult_WhenNothingMatches', async () => {
    new StubApiServer().on('GET', searchApiPath('zzz'), jsonResponse(200, searchResponse([]))).install()

    renderAppRoute('/search?q=zzz')

    expect(await screen.findByRole('heading', { level: 3, name: 'Chưa tìm thấy kết quả phù hợp.' })).toBeInTheDocument()
    expect(screen.queryByRole('alert')).toBeNull()
    expect(screen.queryByRole('button', { name: 'Bỏ bộ lọc' })).toBeNull()
    expect(screen.getByRole('link', { name: 'Xem các Series' })).toHaveAttribute('href', '/series')
    expect(screen.getByRole('link', { name: 'Duyệt theo chủ đề' })).toHaveAttribute('href', '/topics')
  })

  it('click_ShouldClearQueryAndFilter_WhenResetIsPressedAfterNoResult', async () => {
    new StubApiServer().on('GET', searchApiPath('zzz'), jsonResponse(200, searchResponse([]))).install()
    const user = userEvent.setup()
    renderAppRoute('/search?q=zzz')

    await user.click(await screen.findByRole('button', { name: 'Đặt lại tìm kiếm' }))

    expect(screen.getByTestId('search').textContent).toBe('')
    expect(screen.getByRole('searchbox', SEARCHBOX)).toHaveValue('')
    expect(screen.queryByRole('heading', { level: 2, name: /Kết quả cho/ })).toBeNull()
  })

  it('click_ShouldEmptyTheBoxAndKeepTheUrl_WhenClearIsPressed', async () => {
    new StubApiServer().on('GET', searchApiPath('java'), jsonResponse(200, searchResponse([contentItem()]))).install()
    const user = userEvent.setup()
    renderAppRoute('/search?q=java')

    await user.click(await screen.findByRole('button', { name: 'Xóa từ khóa' }))

    expect(screen.getByRole('searchbox', SEARCHBOX)).toHaveValue('')
    expect(screen.getByRole('searchbox', SEARCHBOX)).toHaveFocus()
    expect(screen.queryByRole('button', { name: 'Xóa từ khóa' })).toBeNull()
    expect(screen.getByTestId('search')).toHaveTextContent('?q=java')
  })

  it('click_ShouldPressAllAndReleaseEveryType_WhenAllIsPressed', async () => {
    const user = userEvent.setup()
    vi.stubGlobal('fetch', vi.fn())
    renderAppRoute('/search')
    const all = screen.getByRole('button', { name: 'Tất cả' })
    const news = screen.getByRole('button', { name: 'Tin công nghệ' })
    expect(all).toHaveAttribute('aria-pressed', 'true')

    await user.click(news)
    await user.click(screen.getByRole('button', { name: 'Module' }))

    expect(all).toHaveAttribute('aria-pressed', 'false')
    expect(news).toHaveAttribute('aria-pressed', 'true')

    await user.click(all)

    expect(all).toHaveAttribute('aria-pressed', 'true')
    expect(news).toHaveAttribute('aria-pressed', 'false')
    expect(screen.getByRole('button', { name: 'Module' })).toHaveAttribute('aria-pressed', 'false')
  })

  it('click_ShouldSearchWithoutFilter_WhenNoResultOffersToDropTheFilter', async () => {
    const api = new StubApiServer()
      .on('GET', searchApiPath('zzz', { types: 'news' }), jsonResponse(200, searchResponse([])))
      .on('GET', searchApiPath('zzz'), jsonResponse(200, searchResponse([contentItem({ title: 'Zzz bài' })])))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/search?q=zzz&types=news')

    await user.click(await screen.findByRole('button', { name: 'Bỏ bộ lọc' }))

    expect(await screen.findByRole('link', { name: 'Zzz bài' })).toBeInTheDocument()
    expect(screen.getByTestId('search')).toHaveTextContent('?q=zzz')
    expect(screen.getByTestId('search')).not.toHaveTextContent('types')
    expect(api.requests).toHaveLength(2)
  })

  it('render_ShouldShowTheErrorAtTheFilterAndKeepTheInput_WhenTheServerRejectsAType', async () => {
    new StubApiServer()
      .on('GET', searchApiPath('java', { types: 'abc' }), problemResponse(400, 'INVALID_RESULT_TYPE'))
      .install()

    renderAppRoute('/search?q=java&types=abc')

    expect(await screen.findByRole('alert')).toHaveTextContent('Bộ lọc loại nội dung chưa hợp lệ')
    expect(screen.getByRole('searchbox', SEARCHBOX)).toHaveValue('java')
    expect(screen.queryByText('Chưa tìm thấy kết quả phù hợp.')).toBeNull()
  })

  it('render_ShouldShowTheErrorAtTheQueryBox_WhenTheServerRejectsTheQuery', async () => {
    new StubApiServer().on('GET', searchApiPath('java'), problemResponse(400, 'INVALID_SEARCH_QUERY')).install()

    renderAppRoute('/search?q=java')

    expect(await screen.findByRole('alert')).toHaveTextContent('Từ khóa cần có từ 1 đến 300 ký tự')
    expect(screen.getByRole('searchbox', SEARCHBOX)).toHaveAttribute('aria-invalid', 'true')
    expect(screen.getByRole('searchbox', SEARCHBOX)).toHaveValue('java')
  })

  it('click_ShouldSearchAgainAndKeepTheQuery_WhenTheServerFailsAndRetryIsPressed', async () => {
    new StubApiServer()
      .on(
        'GET',
        searchApiPath('java'),
        problemResponse(500, 'INTERNAL_ERROR'),
        jsonResponse(200, searchResponse([contentItem({ title: 'Java sau khi thử lại' })])),
      )
      .install()
    const user = userEvent.setup()
    renderAppRoute('/search?q=java')

    expect(await screen.findByRole('alert')).toHaveTextContent('Search hiện không thể hoàn thành.')
    expect(screen.getByRole('searchbox', SEARCHBOX)).toHaveValue('java')
    expect(screen.queryByText('Chưa tìm thấy kết quả phù hợp.')).toBeNull()

    await user.click(screen.getByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByRole('link', { name: 'Java sau khi thử lại' })).toBeInTheDocument()
  })

  it('submit_ShouldWriteTheUrlAndSearch_WhenTheFormIsSubmittedWithAFilter', async () => {
    const api = new StubApiServer()
      .on(
        'GET',
        searchApiPath('java spring', { types: 'module' }),
        jsonResponse(200, searchResponse([contentItem({ type: 'module', slug: 'thread-co-ban', title: 'Thread cơ bản' })])),
      )
      .install()
    const user = userEvent.setup()
    renderAppRoute('/search')

    await user.type(screen.getByRole('searchbox', SEARCHBOX), '  java spring ')
    await user.click(screen.getByRole('button', { name: 'Module' }))
    await user.click(screen.getByRole('button', { name: 'Tìm kiếm' }))

    expect(await screen.findByRole('link', { name: 'Thread cơ bản' })).toHaveAttribute('href', '/modules/thread-co-ban')
    expect(screen.getByTestId('search')).toHaveTextContent('?q=java+spring&types=module')
    expect(api.requests.map((request) => request.path).filter((path) => path.includes('/search'))).toEqual([
      searchApiPath('java spring', { types: 'module' }),
    ])
  })

  it('submit_ShouldNotSearch_WhenTheBoxIsBlank', async () => {
    const fetchSpy = vi.fn()
    vi.stubGlobal('fetch', fetchSpy)
    const user = userEvent.setup()
    renderAppRoute('/search')

    await user.type(screen.getByRole('searchbox', SEARCHBOX), '   ')
    await user.click(screen.getByRole('button', { name: 'Tìm kiếm' }))

    expect(searchCalls(fetchSpy)).toEqual([])
    expect(screen.getByTestId('search').textContent).toBe('')
  })

  it('render_ShouldTickOnlyTheValidTypesOfTheUrl_WhenTypesHasAnUnknownToken', async () => {
    new StubApiServer()
      .on('GET', searchApiPath('java', { types: 'abc,article' }), problemResponse(400, 'INVALID_RESULT_TYPE'))
      .install()

    renderAppRoute('/search?q=java&types=abc,article')

    await screen.findByRole('alert')
    expect(screen.getByRole('button', { name: 'Bài viết' })).toHaveAttribute('aria-pressed', 'true')
    expect(screen.getByRole('button', { name: 'Module' })).toHaveAttribute('aria-pressed', 'false')
    expect(screen.getByRole('button', { name: 'Tất cả' })).toHaveAttribute('aria-pressed', 'false')
  })

  it('click_ShouldAppendTheNextPage_WhenShowMoreIsPressed', async () => {
    new StubApiServer()
      .on(
        'GET',
        searchApiPath('java'),
        jsonResponse(200, searchResponse([contentItem({ id: 'a', slug: 'bai-a', title: 'Bài A' })], { hasMore: true })),
      )
      .on(
        'GET',
        searchApiPath('java', { page: 1 }),
        jsonResponse(200, searchResponse([contentItem({ id: 'b', slug: 'bai-b', title: 'Bài B' })], { page: 1 })),
      )
      .install()
    const user = userEvent.setup()
    renderAppRoute('/search?q=java')

    await user.click(await screen.findByRole('button', { name: 'Xem thêm kết quả' }))

    expect(await screen.findByRole('link', { name: 'Bài B' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Bài A' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Xem thêm kết quả' })).toBeNull()
  })

  it('click_ShouldKeepTheListAndShowAnError_WhenShowMoreFails', async () => {
    new StubApiServer()
      .on(
        'GET',
        searchApiPath('java'),
        jsonResponse(200, searchResponse([contentItem({ id: 'a', slug: 'bai-a', title: 'Bài A' })], { hasMore: true })),
      )
      .on('GET', searchApiPath('java', { page: 1 }), problemResponse(500, 'INTERNAL_ERROR'))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/search?q=java')

    await user.click(await screen.findByRole('button', { name: 'Xem thêm kết quả' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải thêm được kết quả')
    expect(screen.getByRole('link', { name: 'Bài A' })).toBeInTheDocument()
    expect(screen.queryByText('Chưa tìm thấy kết quả phù hợp.')).toBeNull()
    expect(screen.getByRole('button', { name: 'Thử lại' })).toBeEnabled()
  })

  it('render_ShouldOfferTopicsAndBrowsePages_WhenThereIsNoQuery', async () => {
    new StubApiServer().on('GET', TOPICS_PATH, jsonResponse(200, topicDiscovery(JAVA_TOPIC_REF))).install()

    renderAppRoute('/search')

    const browse = screen.getByRole('region', { name: 'Chưa biết gõ gì?' })
    const topics = await within(browse).findByRole('list', { name: 'Các chủ đề công khai' })
    expect(within(topics).getByRole('link', { name: 'Java' })).toHaveAttribute('href', '/topics/java')
    expect(within(browse).getByRole('link', { name: 'Các Series học theo lộ trình' })).toHaveAttribute('href', '/series')
    expect(within(browse).getByRole('link', { name: 'Tin công nghệ mới đăng' })).toHaveAttribute('href', '/news')
  })

  it('render_ShouldSayWhichTypesTheResultsAreLimitedTo_WhenTheUrlHasAFilter', async () => {
    new StubApiServer()
      .on('GET', searchApiPath('java', { types: 'article,news' }), jsonResponse(200, searchResponse([contentItem()])))
      .install()

    renderAppRoute('/search?q=java&types=article,news')

    expect(await screen.findByText('Chỉ trong: Bài viết, Tin công nghệ')).toBeInTheDocument()
    expect(screen.queryByRole('region', { name: 'Chưa biết gõ gì?' })).toBeNull()
  })

  it('click_ShouldEmptyTheResultsAndGoBackToTheStart_WhenStartOverIsPressed', async () => {
    new StubApiServer()
      .on('GET', searchApiPath('java', { types: 'news' }), jsonResponse(200, searchResponse([contentItem()])))
      .on('GET', TOPICS_PATH, jsonResponse(200, topicDiscovery(JAVA_TOPIC_REF)))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/search?q=java&types=news')
    await screen.findByRole('list', { name: 'Kết quả tìm kiếm' })

    await user.click(screen.getByRole('button', { name: 'Tìm với từ khóa khác' }))

    expect(screen.getByTestId('search').textContent).toBe('')
    expect(screen.queryByRole('list', { name: 'Kết quả tìm kiếm' })).toBeNull()
    expect(screen.getByRole('heading', { level: 1, name: 'Tìm trong Ajarline' })).toBeInTheDocument()
    expect(screen.getByRole('searchbox', SEARCHBOX)).toHaveValue('')
    expect(screen.getByRole('searchbox', SEARCHBOX)).toHaveFocus()
    expect(screen.getByRole('button', { name: 'Tất cả' })).toHaveAttribute('aria-pressed', 'true')
  })

  it('submit_ShouldBringTheResultsUp_WhenEnterIsPressed', async () => {
    new StubApiServer()
      .on('GET', '/api/v1/topics', jsonResponse(200, topicDiscovery()))
      .on('GET', searchApiPath('java'), jsonResponse(200, searchResponse([contentItem()])))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/search')
    expect(scrollIntoView).not.toHaveBeenCalled()

    await user.type(screen.getByRole('searchbox', SEARCHBOX), 'java{Enter}')
    expect(scrollIntoView).toHaveBeenCalledTimes(1)
    // The same words sent again bring the results up again.
    await user.click(screen.getByRole('button', { name: 'Tìm kiếm' }))

    expect(scrollIntoView).toHaveBeenCalledTimes(2)
    expect(scrollIntoView.mock.contexts[0]).toHaveClass('results')
  })

  it('scroll_ShouldDockTheBoxAndCloseItInSteps_WhenThePagePassesIt', () => {
    new StubApiServer().on('GET', '/api/v1/topics', jsonResponse(200, topicDiscovery())).install()
    renderAppRoute('/search')
    const bar = screen.getByRole('searchbox', SEARCHBOX).closest<HTMLElement>('.search-bar')!
    const slotTop = vi.spyOn(bar.parentElement!, 'getBoundingClientRect')
    // The header ends at 0 here, so a slot above 0 has passed under it.
    const scrollTo = (y: number, top: number) =>
      act(() => {
        vi.stubGlobal('scrollY', y)
        slotTop.mockReturnValue({ top } as DOMRect)
        fireEvent.scroll(window)
      })

    scrollTo(100, 160)
    expect(bar).not.toHaveClass('is-docked')
    scrollTo(320, -60)
    expect(bar).toHaveClass('is-docked')
    expect(bar).not.toHaveClass('is-compact')
    expect(bar.style.getPropertyValue('--p')).toBe('0.500')
    scrollTo(700, -440)
    expect(bar).toHaveClass('is-docked', 'is-compact')
    expect(bar.style.getPropertyValue('--p')).toBe('1.000')
    scrollTo(0, 260)
    expect(bar).not.toHaveClass('is-docked')
    expect(bar.style.getPropertyValue('--p')).toBe('')
  })
})
