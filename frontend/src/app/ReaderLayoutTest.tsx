import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'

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
import { JAVA_TOPIC_REF, topicDiscovery, TOPICS_PATH } from '../features/topic-browsing/fixture/publicTopicFixture'
import { jsonResponse, StubApiServer } from '../shared/api/testsupport/StubApiServer'
import { renderAppRoute } from './testsupport/renderAppRoute'

function mainNavigation(): HTMLElement {
  return screen.getByRole('navigation', { name: 'Điều hướng chính' })
}

describe('ReaderLayout', () => {
  it('render_ShouldLinkHomeAndTopics_WhenReaderPageOpens', () => {
    renderAppRoute('/')

    const home = within(mainNavigation()).getByRole('link', { name: 'Trang chủ' })
    const topics = within(mainNavigation()).getByRole('link', { name: 'Chủ đề' })
    expect(home).toHaveAttribute('href', '/')
    expect(home).toHaveAttribute('aria-current', 'page')
    expect(topics).toHaveAttribute('href', '/topics')
    expect(topics).not.toHaveAttribute('aria-current')
  })

  it('navigate_ShouldOpenTopicIndex_WhenTopicsLinkIsClicked', async () => {
    new StubApiServer().on('GET', TOPICS_PATH, jsonResponse(200, topicDiscovery(JAVA_TOPIC_REF))).install()
    const user = userEvent.setup()
    renderAppRoute('/')

    await user.click(within(mainNavigation()).getByRole('link', { name: 'Chủ đề' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Chủ đề' })).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/topics')
    expect(within(mainNavigation()).getByRole('link', { name: 'Chủ đề' })).toHaveAttribute('aria-current', 'page')
    expect(within(mainNavigation()).getByRole('link', { name: 'Trang chủ' })).not.toHaveAttribute('aria-current')
  })

  it('render_ShouldNotLinkToAdmin_WhenReaderPageOpens', () => {
    renderAppRoute('/')

    expect(screen.queryByRole('link', { name: /quản trị|admin|đăng nhập/i })).toBeNull()
  })

  it('render_ShouldLinkSeries_WhenTheApiHasNotAnswered', () => {
    vi.stubGlobal('fetch', () => new Promise<Response>(() => {}))

    renderAppRoute('/')

    const series = within(mainNavigation()).getByRole('link', { name: 'Series' })
    expect(series).toHaveAttribute('href', '/series')
    expect(series).not.toHaveAttribute('aria-current')
  })

  it('navigate_ShouldOpenSeriesIndex_WhenSeriesLinkIsClicked', async () => {
    new StubApiServer()
      .on('GET', seriesCollectionApiPath(0), jsonResponse(200, seriesCollectionResponse([seriesSummary()])))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/')

    await user.click(within(mainNavigation()).getByRole('link', { name: 'Series' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Series' })).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/series')
    expect(within(mainNavigation()).getByRole('link', { name: 'Series' })).toHaveAttribute('aria-current', 'page')
    expect(within(mainNavigation()).getByRole('link', { name: 'Trang chủ' })).not.toHaveAttribute('aria-current')
  })

  it('render_ShouldLinkNews_WhenTheApiHasNotAnswered', () => {
    vi.stubGlobal('fetch', () => new Promise<Response>(() => {}))

    renderAppRoute('/')

    const news = within(mainNavigation()).getByRole('link', { name: 'Tin công nghệ' })
    expect(news).toHaveAttribute('href', '/news')
    expect(news).not.toHaveAttribute('aria-current')
  })

  it('navigate_ShouldOpenNewsIndex_WhenNewsLinkIsClicked', async () => {
    new StubApiServer()
      .on('GET', newsCollectionApiPath(0), jsonResponse(200, newsCollectionResponse([newsSummary()])))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/')

    await user.click(within(mainNavigation()).getByRole('link', { name: 'Tin công nghệ' }))

    expect(await screen.findByRole('heading', { level: 1, name: 'Tin công nghệ' })).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/news')
    expect(within(mainNavigation()).getByRole('link', { name: 'Tin công nghệ' })).toHaveAttribute(
      'aria-current',
      'page',
    )
    expect(within(mainNavigation()).getByRole('link', { name: 'Trang chủ' })).not.toHaveAttribute('aria-current')
  })

  it('render_ShouldListAboutLastAndMarkIt_WhenAboutIsOpened', () => {
    renderAppRoute('/about')

    const links = within(mainNavigation()).getAllByRole('link')
    expect(links.map((link) => link.textContent)).toEqual([
      'Trang chủ',
      'Chủ đề',
      'Series',
      'Tin công nghệ',
      'Tìm kiếm',
      'Về Ajarline',
    ])
    const about = within(mainNavigation()).getByRole('link', { name: 'Về Ajarline' })
    expect(about).toHaveAttribute('href', '/about')
    expect(about).toHaveAttribute('aria-current', 'page')
    expect(within(mainNavigation()).getByRole('link', { name: 'Trang chủ' })).not.toHaveAttribute('aria-current')
  })

  it('navigate_ShouldOpenAbout_WhenAboutLinkIsClicked', async () => {
    vi.stubGlobal('fetch', () => new Promise<Response>(() => {}))
    const user = userEvent.setup()
    renderAppRoute('/')

    await user.click(within(mainNavigation()).getByRole('link', { name: 'Về Ajarline' }))

    expect(screen.getByRole('heading', { level: 1, name: 'Về Ajarline' })).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/about')
    expect(within(mainNavigation()).getByRole('link', { name: 'Về Ajarline' })).toHaveAttribute('aria-current', 'page')
  })

  it('render_ShouldShowFooterLinks_WhenReaderPageOpens', () => {
    renderAppRoute('/about')

    const footer = screen.getByRole('contentinfo')
    const links = within(within(footer).getByRole('navigation', { name: 'Liên kết cuối trang' })).getAllByRole('link')
    expect(links.map((link) => [link.textContent, link.getAttribute('href')])).toEqual([
      ['Chủ đề', '/topics'],
      ['Về Ajarline', '/about'],
    ])
  })

  it('click_ShouldOpenAndCloseMenu_WhenToggleIsPressed', async () => {
    const user = userEvent.setup()
    renderAppRoute('/about')

    const closed = screen.getByRole('button', { name: 'Mở menu' })
    expect(closed).toHaveAttribute('aria-expanded', 'false')
    expect(mainNavigation()).not.toHaveClass('is-open')

    await user.click(closed)

    expect(screen.getByRole('button', { name: 'Đóng menu' })).toHaveAttribute('aria-expanded', 'true')
    expect(mainNavigation()).toHaveClass('is-open')

    await user.click(screen.getByRole('button', { name: 'Đóng menu' }))

    expect(screen.getByRole('button', { name: 'Mở menu' })).toHaveAttribute('aria-expanded', 'false')
    expect(mainNavigation()).not.toHaveClass('is-open')
  })

  it('keyboard_ShouldCloseMenu_WhenEscapeIsPressed', async () => {
    const user = userEvent.setup()
    renderAppRoute('/about')
    await user.click(screen.getByRole('button', { name: 'Mở menu' }))

    await user.keyboard('{Escape}')

    expect(screen.getByRole('button', { name: 'Mở menu' })).toHaveAttribute('aria-expanded', 'false')
  })

  it('click_ShouldCloseMenu_WhenALinkIsChosen', async () => {
    vi.stubGlobal('fetch', () => new Promise<Response>(() => {}))
    const user = userEvent.setup()
    renderAppRoute('/about')
    await user.click(screen.getByRole('button', { name: 'Mở menu' }))

    await user.click(within(mainNavigation()).getByRole('link', { name: 'Series' }))

    expect(screen.getByRole('button', { name: 'Mở menu' })).toHaveAttribute('aria-expanded', 'false')
  })

  it('render_ShouldUseWideColumn_WhenAHubIsOpened', () => {
    vi.stubGlobal('fetch', () => new Promise<Response>(() => {}))

    renderAppRoute('/series')

    expect(screen.getByRole('main')).toHaveClass('reader-main-wide')
  })

  it('render_ShouldUseReadingColumn_WhenAnArticleIsOpened', () => {
    vi.stubGlobal('fetch', () => new Promise<Response>(() => {}))

    renderAppRoute('/articles/hieu-protobuf')

    expect(screen.getByRole('main')).not.toHaveClass('reader-main-wide')
  })

  it('render_ShouldMarkSearchAsCurrent_WhenSearchIsOpened', () => {
    renderAppRoute('/search')

    const search = within(mainNavigation()).getByRole('link', { name: 'Tìm kiếm' })
    expect(search).toHaveAttribute('href', '/search')
    expect(search).toHaveAttribute('aria-current', 'page')
    expect(within(mainNavigation()).getByRole('link', { name: 'Trang chủ' })).not.toHaveAttribute('aria-current')
  })

  it('navigate_ShouldOpenSearch_WhenSearchLinkIsClicked', async () => {
    const user = userEvent.setup()
    renderAppRoute('/about')

    await user.click(within(mainNavigation()).getByRole('link', { name: 'Tìm kiếm' }))

    expect(screen.getByRole('heading', { level: 1, name: 'Bạn đang muốn tìm hiểu điều gì?' })).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/search')
  })
})
