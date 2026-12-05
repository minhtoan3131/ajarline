import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { renderAppRoute } from '../app/testsupport/renderAppRoute'
import {
  newsCollectionApiPath,
  newsCollectionResponse,
  newsSummary,
} from '../features/news-reading/fixture/publicNewsFixture'
import { jsonResponse, problemResponse, StubApiServer } from '../shared/api/testsupport/StubApiServer'

const FIRST = newsSummary({ topics: [{ id: '3b1e7c52-8f4a-4d2b-9c61-0a5e2f7d8b94', slug: 'java', name: 'Java', picture: null }] })
const SECOND = newsSummary({
  id: '2c7e9a14-6b3d-4f80-9a25-d1e8f0b4c6a3',
  slug: 'java-26-ra-mat',
  title: 'Java 26 ra mắt',
  summary: 'Các thay đổi chính của bản mới.',
  topics: [],
  publishedAt: '2026-11-02T02:00:00Z',
})
/** Nine items: seven for the front, then one in November and one in October. */
const NINE = [
  '2026-11-21',
  '2026-11-20',
  '2026-11-19',
  '2026-11-18',
  '2026-11-16',
  '2026-11-14',
  '2026-11-12',
  '2026-11-03',
  '2026-10-28',
].map((day, index) =>
  newsSummary({
    id: `0000000${index}-0000-4000-8000-000000000000`,
    slug: `tin-so-${index + 1}`,
    title: `Tin số ${index + 1}`,
    topics: [],
    publishedAt: `${day}T03:00:00Z`,
  }),
)

describe('NewsIndexPage', () => {
  it('render_ShouldShowLoadingFirst_WhenIndexIsRequested', () => {
    new StubApiServer().on('GET', newsCollectionApiPath(0), jsonResponse(200, newsCollectionResponse([FIRST]))).install()

    renderAppRoute('/news')

    expect(screen.getByRole('status')).toHaveTextContent('Đang tải danh sách tin…')
  })

  it('render_ShouldKeepHeadingWhileLoading_WhenIndexIsRequested', () => {
    new StubApiServer().on('GET', newsCollectionApiPath(0), jsonResponse(200, newsCollectionResponse([FIRST]))).install()

    renderAppRoute('/news')

    expect(screen.getByRole('heading', { level: 1, name: 'Tin công nghệ' })).toBeInTheDocument()
    expect(screen.getByRole('status')).toHaveTextContent('Đang tải danh sách tin…')
  })

  it('render_ShouldKeepHeadingAndOfferRetry_WhenServerFails', async () => {
    new StubApiServer().on('GET', newsCollectionApiPath(0), problemResponse(500, 'INTERNAL_ERROR')).install()

    renderAppRoute('/news')

    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải được danh sách tin')
    expect(screen.getByRole('heading', { level: 1, name: 'Tin công nghệ' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Thử lại' })).toBeInTheDocument()
  })

  it('render_ShouldPutNewestLargeAndNextSixInColumns_WhenFirstPageIsShown', async () => {
    new StubApiServer()
      .on('GET', newsCollectionApiPath(0), jsonResponse(200, newsCollectionResponse(NINE)))
      .install()

    renderAppRoute('/news')

    const hero = await screen.findByRole('region', { name: 'Tin mới nhất' })
    const lead = within(hero).getByRole('article')
    expect(within(lead).getByRole('heading', { level: 2 })).toHaveTextContent('Tin số 1')
    expect(lead).toHaveTextContent('Thứ Bảy, 21.11.2026')
    const band = screen.getByRole('region', { name: 'Mới đăng' })
    const aside = within(band).getByRole('list', { name: 'Các tin mới khác' })
    expect(within(aside).getAllByRole('heading', { level: 3 }).map((heading) => heading.textContent)).toEqual([
      'Tin số 2',
      'Tin số 3',
      'Tin số 4',
      'Tin số 5',
      'Tin số 6',
      'Tin số 7',
    ])
    expect(screen.queryByText(/Nổi bật|Đề xuất|Nóng/)).toBeNull()
    expect(screen.queryByText(/^\d+ (bản )?tin$/)).toBeNull()
  })

  it('render_ShouldGroupTheRestByMonthWithTheirDay_WhenFirstPageHasMoreThanSeven', async () => {
    new StubApiServer()
      .on('GET', newsCollectionApiPath(0), jsonResponse(200, newsCollectionResponse(NINE)))
      .install()

    renderAppRoute('/news')

    const river = await screen.findByRole('region', { name: 'Tin trước đó' })
    const months = within(river).getAllByRole('heading', { level: 3 }).map((heading) => heading.textContent)
    expect(months).toEqual(['Tháng 11, 2026', 'Tháng 10, 2026'])
    const october = within(river).getByRole('list', { name: 'Các tin tháng 10, 2026' })
    expect(within(october).getByRole('heading', { level: 4 })).toHaveTextContent('Tin số 9')
    expect(october).toHaveTextContent('Thứ Tư, 28.10.2026')
  })

  it('render_ShouldListEachTopicOfThePageOnce_WhenRiverIsShown', async () => {
    const java = { id: '3b1e7c52-8f4a-4d2b-9c61-0a5e2f7d8b94', slug: 'java', name: 'Java', picture: null }
    const tagged = NINE.map((news) => ({ ...news, topics: [java] }))
    new StubApiServer()
      .on('GET', newsCollectionApiPath(0), jsonResponse(200, newsCollectionResponse(tagged)))
      .install()

    renderAppRoute('/news')

    const side = await screen.findByRole('complementary', { name: 'Chủ đề trên trang này' })
    expect(within(side).getAllByRole('link')).toHaveLength(1)
    expect(within(side).getByRole('link', { name: 'Java' })).toHaveAttribute('href', '/topics/java')
  })

  it('render_ShouldKeepServerOrderAndLinkEachNews_WhenNewsExist', async () => {
    const api = new StubApiServer()
      .on('GET', newsCollectionApiPath(0), jsonResponse(200, newsCollectionResponse([FIRST, SECOND])))
      .install()

    renderAppRoute('/news')

    const hero = await screen.findByRole('region', { name: 'Tin mới nhất' })
    const band = screen.getByRole('region', { name: 'Mới đăng' })
    expect(within(hero).getByRole('link', { name: 'Spring Boot 4.1 ra mắt' })).toHaveAttribute(
      'href',
      '/news/spring-boot-4-1',
    )
    expect(within(band).getByRole('link', { name: 'Java 26 ra mắt' })).toHaveAttribute('href', '/news/java-26-ra-mat')
    expect(within(band).getByText('Các thay đổi chính của bản mới.')).toBeInTheDocument()
    expect(hero).toHaveTextContent('04.11.2026')
    expect(band).toHaveTextContent('02.11.2026')
    const topics = within(hero).getByRole('list', { name: 'Chủ đề của Spring Boot 4.1 ra mắt' })
    expect(within(topics).getByRole('link', { name: 'Java' })).toHaveAttribute('href', '/topics/java')
    expect(within(band).queryByRole('list', { name: 'Chủ đề của Java 26 ra mắt' })).toBeNull()
    expect(screen.queryByRole('region', { name: 'Tin trước đó' })).toBeNull()
    expect(screen.queryByRole('navigation', { name: 'Phân trang' })).toBeNull()
    expect(api.requests.map((request) => request.path)).toEqual([newsCollectionApiPath(0)])
  })

  it('render_ShouldSayWhenNewestItemWasPublished_WhenFirstPageIsShown', async () => {
    new StubApiServer()
      .on('GET', newsCollectionApiPath(0), jsonResponse(200, newsCollectionResponse([FIRST, SECOND])))
      .install()

    renderAppRoute('/news')

    expect(await screen.findByText(/Tin mới nhất đăng ngày/)).toHaveTextContent(
      'Tin mới nhất đăng ngày Thứ Tư, 04.11.2026',
    )
  })

  it('render_ShouldListEveryItemByMonthWithoutBand_WhenLaterPageIsShown', async () => {
    new StubApiServer()
      .on('GET', newsCollectionApiPath(1), jsonResponse(200, newsCollectionResponse([FIRST, SECOND], { page: 1 })))
      .install()

    renderAppRoute('/news?page=1')

    const river = await screen.findByRole('region', { name: 'Tin trang 2' })
    expect(within(river).getAllByRole('heading', { level: 4 }).map((heading) => heading.textContent)).toEqual([
      'Spring Boot 4.1 ra mắt',
      'Java 26 ra mắt',
    ])
    expect(screen.queryByRole('region', { name: 'Mới đăng' })).toBeNull()
    expect(screen.queryByText(/Tin mới nhất đăng ngày/)).toBeNull()
  })

  it('render_ShouldSayThereAreNoNews_WhenFirstPageIsEmpty', async () => {
    new StubApiServer().on('GET', newsCollectionApiPath(0), jsonResponse(200, newsCollectionResponse([]))).install()

    renderAppRoute('/news')

    expect(await screen.findByRole('heading', { name: 'Chưa có tin nào được công khai' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Xem các chủ đề' })).toHaveAttribute('href', '/topics')
    expect(screen.getByRole('heading', { level: 1, name: 'Tin công nghệ' })).toBeInTheDocument()
    expect(screen.queryByRole('list', { name: 'Các tin' })).toBeNull()
  })

  it('render_ShouldOfferFirstPage_WhenPageAfterLastIsEmpty', async () => {
    new StubApiServer()
      .on('GET', newsCollectionApiPath(2), jsonResponse(200, newsCollectionResponse([], { page: 2 })))
      .install()

    renderAppRoute('/news?page=2')

    expect(await screen.findByRole('heading', { name: 'Trang này không còn nội dung' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Về trang đầu' })).toHaveAttribute('href', '/news')
    expect(screen.queryByText('Chưa có tin nào được công khai')).toBeNull()
  })

  it('render_ShouldShowFailureWithRetryAndNoEmptyMessage_WhenServerFails', async () => {
    new StubApiServer()
      .on(
        'GET',
        newsCollectionApiPath(0),
        problemResponse(500, 'INTERNAL_ERROR'),
        jsonResponse(200, newsCollectionResponse([FIRST])),
      )
      .install()
    const user = userEvent.setup()
    renderAppRoute('/news')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Không tải được danh sách tin')
    expect(screen.queryByText(/Chưa có tin/)).toBeNull()

    await user.click(screen.getByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByRole('link', { name: 'Spring Boot 4.1 ra mắt' })).toBeInTheDocument()
  })

  it('navigate_ShouldLoadNextPageAndKeepFirstPageWithoutPageQuery_WhenNextIsClicked', async () => {
    const api = new StubApiServer()
      .on('GET', newsCollectionApiPath(0), jsonResponse(200, newsCollectionResponse([FIRST], { hasMore: true })))
      .on('GET', newsCollectionApiPath(1), jsonResponse(200, newsCollectionResponse([SECOND], { page: 1 })))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/news')
    const firstPagination = await screen.findByRole('navigation', { name: 'Phân trang' })
    expect(firstPagination).toHaveTextContent('Trang 1')

    await user.click(within(firstPagination).getByRole('link', { name: 'Trang sau' }))

    expect(await screen.findByRole('link', { name: 'Java 26 ra mắt' })).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/news')
    expect(screen.getByTestId('search')).toHaveTextContent('?page=1')
    const secondPagination = screen.getByRole('navigation', { name: 'Phân trang' })
    expect(within(secondPagination).getByRole('link', { name: 'Trang trước' })).toHaveAttribute('href', '/news')
    expect(within(secondPagination).queryByRole('link', { name: 'Trang sau' })).toBeNull()
    expect(api.requestsTo('GET', newsCollectionApiPath(1))).toHaveLength(1)
  })

  it.each(['abc', '-1', '1.5', ''])('render_ShouldOpenFirstPage_WhenPageQueryIsMalformed (%j)', async (value) => {
    const api = new StubApiServer()
      .on('GET', newsCollectionApiPath(0), jsonResponse(200, newsCollectionResponse([FIRST])))
      .install()

    renderAppRoute(`/news?page=${value}`)

    expect(await screen.findByRole('link', { name: 'Spring Boot 4.1 ra mắt' })).toBeInTheDocument()
    expect(api.requestsTo('GET', newsCollectionApiPath(0))).toHaveLength(1)
  })

  it('render_ShouldShowALocalPhotoWithItsCredit_AtTheEndOfThePage', () => {
    new StubApiServer().on('GET', newsCollectionApiPath(0), jsonResponse(200, newsCollectionResponse([FIRST]))).install()

    renderAppRoute('/news')

    const end = screen.getByRole('region', { name: 'Tìm một tin cũ hơn' })
    const photo = within(end).getByRole('img', { name: 'Chồng báo giấy xếp nghiêng, chụp cận gáy báo' })
    expect(photo.getAttribute('src')).not.toContain('unsplash.com')
    expect(within(end).getByText('Ảnh: Unsplash')).toBeInTheDocument()
  })

  it('search_ShouldOfferASecondSearchForOlderNews_AtTheEndOfThePage', async () => {
    new StubApiServer().on('GET', newsCollectionApiPath(0), jsonResponse(200, newsCollectionResponse([FIRST]))).install()
    const user = userEvent.setup()
    renderAppRoute('/news')
    const form = screen.getByRole('search', { name: 'Tìm tin cũ' })

    await user.type(within(form).getByRole('searchbox', { name: 'Tìm một tin cũ hơn' }), 'Java{Enter}')

    expect(screen.getByTestId('search')).toHaveTextContent('?q=Java&types=news')
  })

  it('search_ShouldOpenSearchFilteredToNews_WhenWordsAreSubmitted', async () => {
    new StubApiServer().on('GET', newsCollectionApiPath(0), jsonResponse(200, newsCollectionResponse([FIRST]))).install()
    const user = userEvent.setup()
    renderAppRoute('/news')
    const form = screen.getByRole('search', { name: 'Tìm trong tin công nghệ' })

    await user.click(within(form).getByRole('button', { name: 'Tìm tin' }))
    expect(screen.getByTestId('location')).toHaveTextContent('/news')

    await user.type(within(form).getByRole('searchbox', { name: 'Tìm một tin cũ hơn' }), '  Spring Boot ')
    await user.click(within(form).getByRole('button', { name: 'Tìm tin' }))

    expect(screen.getByTestId('location')).toHaveTextContent('/search')
    expect(screen.getByTestId('search')).toHaveTextContent('?q=Spring+Boot&types=news')
  })
})
