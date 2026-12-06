import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { renderAppRoute } from '../app/testsupport/renderAppRoute'
import {
  moduleApiPath,
  moduleArticleItem,
  publicModule,
  publicSeries,
  secondModuleArticleItem,
  seriesApiPath,
  seriesModuleItem,
} from '../features/learning-navigation/fixture/publicLearningFixture'
import { jsonResponse, problemResponse, StubApiServer } from '../shared/api/testsupport/StubApiServer'
import { rasterRef } from '../shared/media/mediaRefFixture'

const SERIES_API = seriesApiPath('java-concurrency')

const TWO_MODULES = publicSeries({
  modules: [
    seriesModuleItem({ articles: [moduleArticleItem(), secondModuleArticleItem()] }),
    seriesModuleItem({
      id: '8d1e2f3a-4b5c-4d6e-9f70-a1b2c3d4e5f6',
      slug: 'executor',
      title: 'Executor',
      summary: 'Thread pool và Executor.',
      position: 2,
      articles: [
        moduleArticleItem({ id: '4c5d6e7f-8091-4a2b-b3c4-d5e6f708192a', slug: 'thread-pool', title: 'Thread pool' }),
      ],
    }),
  ],
})

function moduleToggle(title: string): HTMLElement {
  return screen.getByRole('button', { name: new RegExp(`bài viết trong ${title}$`) })
}

describe('SeriesPage', () => {
  it('render_ShouldShowLoadingFirst_WhenSeriesIsRequested', () => {
    new StubApiServer().on('GET', SERIES_API, jsonResponse(200, TWO_MODULES)).install()

    renderAppRoute('/series/java-concurrency')

    expect(screen.getByRole('status')).toHaveTextContent('Đang tải Series…')
  })

  it('render_ShouldShowOverviewTopicsAndModulesInOrder_WhenSeriesIsPublic', async () => {
    new StubApiServer().on('GET', SERIES_API, jsonResponse(200, TWO_MODULES)).install()

    renderAppRoute('/series/java-concurrency')

    expect(await screen.findByRole('heading', { level: 1, name: 'Java Concurrency' })).toBeInTheDocument()
    expect(screen.getByText('Học xử lý đồng thời trong Java.')).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 2, name: 'Mục tiêu' })).toBeInTheDocument()
    const topics = screen.getByRole('list', { name: 'Chủ đề của Series' })
    expect(within(topics).getByRole('link', { name: 'Java' })).toHaveAttribute('href', '/topics/java')
    expect(screen.getByRole('link', { name: 'Xem các Series khác' })).toHaveAttribute('href', '/series')
    expect(screen.getByRole('link', { name: 'Xem các chủ đề' })).toHaveAttribute('href', '/topics')
    expect(screen.getAllByRole('heading', { level: 3 }).map((heading) => heading.textContent)).toEqual([
      'Thread cơ bản',
      'Executor',
    ])
  })

  it('render_ShouldLinkModulesAndArticles_WhenSeriesIsPublic', async () => {
    new StubApiServer().on('GET', SERIES_API, jsonResponse(200, TWO_MODULES)).install()

    const user = userEvent.setup()
    renderAppRoute('/series/java-concurrency')

    expect(await screen.findByRole('link', { name: 'Thread cơ bản' })).toHaveAttribute('href', '/modules/thread-co-ban')
    expect(screen.getByRole('link', { name: 'Executor' })).toHaveAttribute('href', '/modules/executor')
    const firstArticles = screen.getByRole('list', { name: 'Các bài viết trong Thread cơ bản' })
    const firstLinks = within(firstArticles).getAllByRole('link')
    expect(firstLinks).toHaveLength(2)
    expect(firstLinks[0]).toHaveAccessibleName('Tạo Thread')
    expect(firstLinks[1]).toHaveAccessibleName('Đồng bộ hoá')
    expect(within(firstArticles).getByRole('link', { name: 'Tạo Thread' })).toHaveAttribute(
      'href',
      '/articles/tao-thread',
    )
    await user.click(moduleToggle('Executor'))
    const secondArticles = screen.getByRole('list', { name: 'Các bài viết trong Executor' })
    expect(within(secondArticles).getByRole('link', { name: 'Thread pool' })).toHaveAttribute(
      'href',
      '/articles/thread-pool',
    )
  })

  it('render_ShouldNotShowProgress_WhenSeriesHasModules', async () => {
    new StubApiServer().on('GET', SERIES_API, jsonResponse(200, TWO_MODULES)).install()

    renderAppRoute('/series/java-concurrency')
    await screen.findByRole('heading', { level: 1, name: 'Java Concurrency' })

    expect(screen.getByRole('main').textContent).not.toMatch(/\d+\s*\/\s*\d+/)
  })

  it('render_ShouldNotRunScript_WhenOverviewHasHtml', async () => {
    const overview = '## Mở đầu\n\n<script>window.hacked = true</script>\n\nĐoạn văn.'
    new StubApiServer()
      .on('GET', SERIES_API, jsonResponse(200, publicSeries({ overviewMarkdown: overview })))
      .install()

    renderAppRoute('/series/java-concurrency')

    expect(await screen.findByRole('heading', { level: 2, name: 'Mở đầu' })).toBeInTheDocument()
    expect(document.querySelector('script')).toBeNull()
    expect(screen.queryByText(/hacked/)).toBeNull()
  })

  it('render_ShouldRequestOnlyThisSeries_WhenOpenedByDirectUrl', async () => {
    const api = new StubApiServer().on('GET', SERIES_API, jsonResponse(200, TWO_MODULES)).install()

    renderAppRoute('/series/java-concurrency')
    await screen.findByRole('heading', { level: 1, name: 'Java Concurrency' })

    expect(api.requests.map((request) => request.path)).toEqual([SERIES_API])
  })

  it('render_ShouldShowGenericNotFound_WhenSeriesIsNotPublic', async () => {
    new StubApiServer().on('GET', SERIES_API, problemResponse(404, 'CONTENT_NOT_FOUND')).install()

    renderAppRoute('/series/java-concurrency')

    expect(await screen.findByText('Nội dung này không khả dụng hoặc không tồn tại.')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Xem các Series' })).toHaveAttribute('href', '/series')
    expect(screen.queryByText(/nháp|draft|unpublish|gỡ|ẩn/i)).toBeNull()
  })

  it('retry_ShouldLoadSeries_WhenTechnicalErrorIsFollowedBySuccess', async () => {
    new StubApiServer()
      .on('GET', SERIES_API, problemResponse(500, 'INTERNAL_ERROR'), jsonResponse(200, TWO_MODULES))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/series/java-concurrency')
    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải được Series')
    expect(screen.queryByText('Nội dung này không khả dụng hoặc không tồn tại.')).toBeNull()

    await user.click(screen.getByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Java Concurrency' })).toBeInTheDocument()
  })

  it.each([
    ['no Module', publicSeries({ modules: [] })],
    ['a Module without Article', publicSeries({ modules: [seriesModuleItem({ articles: [] })] })],
  ])('render_ShouldShowTechnicalErrorWithoutEmptyFrame_WhenSeriesHas (%s)', async (_label, body) => {
    new StubApiServer().on('GET', SERIES_API, jsonResponse(200, body)).install()

    renderAppRoute('/series/java-concurrency')

    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải được Series')
    expect(screen.queryByRole('heading', { level: 2, name: 'Lộ trình các Module' })).toBeNull()
  })

  it('navigate_ShouldOpenModule_WhenModuleIsClicked', async () => {
    new StubApiServer()
      .on('GET', SERIES_API, jsonResponse(200, TWO_MODULES))
      .on('GET', moduleApiPath('thread-co-ban'), jsonResponse(200, publicModule()))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/series/java-concurrency')

    await user.click(await screen.findByRole('link', { name: 'Thread cơ bản' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Thread cơ bản' })).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/modules/thread-co-ban')
  })

  it('render_ShouldOpenOnlyFirstModule_WhenSeriesOpens', async () => {
    new StubApiServer().on('GET', SERIES_API, jsonResponse(200, TWO_MODULES)).install()

    renderAppRoute('/series/java-concurrency')
    await screen.findByRole('heading', { level: 1, name: 'Java Concurrency' })

    expect(moduleToggle('Thread cơ bản')).toHaveAttribute('aria-expanded', 'true')
    expect(moduleToggle('Executor')).toHaveAttribute('aria-expanded', 'false')
    const collapsedPanel = document.getElementById(moduleToggle('Executor').getAttribute('aria-controls') ?? '')
    expect(collapsedPanel).toHaveAttribute('hidden')
    expect(screen.queryByRole('list', { name: 'Các bài viết trong Executor' })).toBeNull()
  })

  it('toggle_ShouldChangeOnlyThatModule_WhenItsButtonIsClicked', async () => {
    new StubApiServer().on('GET', SERIES_API, jsonResponse(200, TWO_MODULES)).install()
    const user = userEvent.setup()
    renderAppRoute('/series/java-concurrency')
    await screen.findByRole('heading', { level: 1, name: 'Java Concurrency' })

    await user.click(moduleToggle('Executor'))

    expect(moduleToggle('Executor')).toHaveAttribute('aria-expanded', 'true')
    expect(moduleToggle('Thread cơ bản')).toHaveAttribute('aria-expanded', 'true')
    expect(screen.getByRole('list', { name: 'Các bài viết trong Executor' })).toBeInTheDocument()

    await user.click(moduleToggle('Thread cơ bản'))

    expect(moduleToggle('Thread cơ bản')).toHaveAttribute('aria-expanded', 'false')
    expect(moduleToggle('Executor')).toHaveAttribute('aria-expanded', 'true')
  })

  it('render_ShouldKeepModuleTitleAsLinkOutsideTheToggle_WhenSeriesOpens', async () => {
    new StubApiServer().on('GET', SERIES_API, jsonResponse(200, TWO_MODULES)).install()

    renderAppRoute('/series/java-concurrency')

    const link = await screen.findByRole('link', { name: 'Executor' })
    expect(link.closest('button')).toBeNull()
    expect(link).toHaveAttribute('href', '/modules/executor')
  })

  it('render_ShouldHideOpenAllButton_WhenSeriesHasOneModule', async () => {
    new StubApiServer().on('GET', SERIES_API, jsonResponse(200, publicSeries())).install()

    renderAppRoute('/series/java-concurrency')
    await screen.findByRole('heading', { level: 1, name: 'Java Concurrency' })

    expect(screen.queryByRole('button', { name: 'Hiện tất cả bài viết' })).toBeNull()
  })

  it('toggleAll_ShouldOpenAndCloseEveryModule_WhenSeriesHasTwoModules', async () => {
    new StubApiServer().on('GET', SERIES_API, jsonResponse(200, TWO_MODULES)).install()
    const user = userEvent.setup()
    renderAppRoute('/series/java-concurrency')
    const titles = ['Thread cơ bản', 'Executor']

    await user.click(await screen.findByRole('button', { name: 'Hiện tất cả bài viết' }))

    for (const title of titles) {
      expect(moduleToggle(title)).toHaveAttribute('aria-expanded', 'true')
    }

    await user.click(screen.getByRole('button', { name: 'Ẩn tất cả bài viết' }))

    for (const title of titles) {
      expect(moduleToggle(title)).toHaveAttribute('aria-expanded', 'false')
    }
  })

  it('render_ShouldShowPathDatesAndCounts_WhenSeriesIsPublic', async () => {
    new StubApiServer().on('GET', SERIES_API, jsonResponse(200, TWO_MODULES)).install()

    renderAppRoute('/series/java-concurrency')
    await screen.findByRole('heading', { level: 1, name: 'Java Concurrency' })

    const path = screen.getByRole('navigation', { name: 'Đường dẫn điều hướng' })
    expect(within(path).getByRole('link', { name: 'Trang chủ' })).toHaveAttribute('href', '/')
    expect(within(path).getByRole('link', { name: 'Series' })).toHaveAttribute('href', '/series')
    expect(within(path).getByText('Java Concurrency')).toHaveAttribute('aria-current', 'page')
    const start = screen.getByRole('complementary', { name: 'Bắt đầu Series' })
    expect(within(start).getByText('2 Module · 3 bài viết')).toBeInTheDocument()
    expect(within(start).getByRole('link', { name: 'Xem lộ trình các Module' })).toHaveAttribute('href', '#modules')
    expect(screen.getByRole('button', { name: '2 bài viết trong Thread cơ bản' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '1 bài viết trong Executor' })).toBeInTheDocument()
    expect(screen.getByRole('main')).toHaveTextContent(/Xuất bản\s*01\.11\.2026/)
    expect(screen.getByRole('main')).not.toHaveTextContent('Cập nhật')
  })

  it('render_ShouldShowUpdateDate_WhenSeriesWasUpdatedOnAnotherDay', async () => {
    new StubApiServer()
      .on('GET', SERIES_API, jsonResponse(200, publicSeries({ updatedAt: '2026-11-10T02:00:00Z' })))
      .install()

    renderAppRoute('/series/java-concurrency')
    await screen.findByRole('heading', { level: 1, name: 'Java Concurrency' })

    expect(screen.getByRole('main')).toHaveTextContent(/Cập nhật\s*10\.11\.2026/)
  })

  it('render_ShouldLinkEachModuleHomeOnce_WhenSeriesIsPublic', async () => {
    new StubApiServer().on('GET', SERIES_API, jsonResponse(200, TWO_MODULES)).install()

    renderAppRoute('/series/java-concurrency')
    await screen.findByRole('heading', { level: 1, name: 'Java Concurrency' })

    const moduleLinks = screen
      .getAllByRole('link')
      .filter((link) => link.getAttribute('href')?.startsWith('/modules/'))
    expect(moduleLinks.map((link) => link.textContent)).toEqual(['Thread cơ bản', 'Executor'])
    expect(screen.queryByText(/Nền tảng|minh họa/i)).toBeNull()
  })

  it('render_ShouldOfferFirstArticleAsStart_WhenSeriesIsPublic', async () => {
    new StubApiServer().on('GET', SERIES_API, jsonResponse(200, TWO_MODULES)).install()

    renderAppRoute('/series/java-concurrency')

    const start = await screen.findByRole('link', { name: 'Đọc bài đầu tiên: Tạo Thread' })
    expect(start).toHaveAttribute('href', '/articles/tao-thread')
    expect(document.querySelector('.start-hint')).toHaveTextContent('Bài 1.1 · Tạo Thread, trong Thread cơ bản')
  })

  it('render_ShouldShowArticleSummaries_WhenModuleIsOpen', async () => {
    new StubApiServer().on('GET', SERIES_API, jsonResponse(200, TWO_MODULES)).install()

    renderAppRoute('/series/java-concurrency')

    const firstArticles = await screen.findByRole('list', { name: 'Các bài viết trong Thread cơ bản' })
    expect(within(firstArticles).getByText('Cách tạo và chạy một Thread.')).toBeInTheDocument()
    expect(within(firstArticles).getByText('Dùng synchronized và lock.')).toBeInTheDocument()
  })

  it('render_ShouldUseFullWidth_WhenSeriesFinishesLoading', async () => {
    new StubApiServer().on('GET', SERIES_API, jsonResponse(200, TWO_MODULES)).install()

    renderAppRoute('/series/java-concurrency')

    expect(screen.getByRole('main').firstElementChild).toHaveClass('reader-page-hub')
    await screen.findByRole('heading', { level: 1, name: 'Java Concurrency' })
    expect(screen.getByRole('main').firstElementChild).toHaveClass('reader-page-full')
  })

  it('render_ShouldShowFigureWithCaption_WhenOverviewHasALibraryImage', async () => {
    const photo = rasterRef()
    const overview = `![Sơ đồ luồng](media:${photo.id} "Hình 1. Luồng đăng nhập")`
    new StubApiServer()
      .on('GET', SERIES_API, jsonResponse(200, publicSeries({ overviewMarkdown: overview, media: { [photo.id]: photo } })))
      .install()

    renderAppRoute('/series/java-concurrency')

    const image = await screen.findByRole('img', { name: 'Sơ đồ luồng' })
    expect(image).toHaveAttribute('src', photo.url)
    expect(image.closest('figure')).toHaveTextContent('Hình 1. Luồng đăng nhập')
  })
})
