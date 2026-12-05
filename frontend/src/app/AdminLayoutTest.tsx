import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { givenAnonymousVisitor, givenSignedInAdmin } from '../features/admin-auth/fixture/adminSessionFixture'
import { activeConcept, CONCEPTS_PATH, conceptList } from '../features/admin-vocabulary/fixture/conceptAdminFixture'
import { activeTopic, TOPICS_PATH, topicList } from '../features/admin-topics/fixture/topicAdminFixture'
import { jsonResponse, problemResponse, StubApiServer } from '../shared/api/testsupport/StubApiServer'
import { renderAppRoute } from './testsupport/renderAppRoute'

describe('AdminLayout', () => {
  it('navigate_ShouldOpenTopicManagement_WhenTopicLinkIsClicked', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList(activeTopic())))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/admin/khong-co-trang-nay')
    const link = await screen.findByRole('link', { name: 'Topic' })
    expect(link).not.toHaveAttribute('aria-current')

    await user.click(link)

    expect(await screen.findByRole('heading', { level: 1, name: 'Topic' })).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/admin/topics')
    expect(screen.getByRole('link', { name: 'Topic' })).toHaveAttribute('aria-current', 'page')
  })

  it('render_ShouldHideNavigation_WhenVisitorIsAnonymous', async () => {
    givenAnonymousVisitor(new StubApiServer()).install()

    renderAppRoute('/admin/login')

    expect(await screen.findByLabelText('Tên đăng nhập')).toBeInTheDocument()
    expect(screen.queryByRole('navigation', { name: 'Điều hướng quản trị' })).toBeNull()
  })

  it('render_ShouldShowOnlyContentLinkInContentGroup_WhenAdminIsSignedIn', async () => {
    givenSignedInAdmin(new StubApiServer()).install()

    renderAppRoute('/admin/khong-co-trang-nay')

    expect(await screen.findByRole('link', { name: 'Content' })).toHaveAttribute('href', '/admin/content')
    expect(screen.queryByRole('link', { name: 'Series' })).toBeNull()
    expect(screen.queryByRole('link', { name: 'Tin' })).toBeNull()
    expect(screen.getByRole('link', { name: 'Topic' })).toHaveAttribute('href', '/admin/topics')
  })

  it('render_ShouldShowMediaLinkInLibraryGroup_WhenAdminIsSignedIn', async () => {
    givenSignedInAdmin(new StubApiServer()).install()

    renderAppRoute('/admin/khong-co-trang-nay')

    expect(await screen.findByRole('link', { name: 'Ảnh' })).toHaveAttribute('href', '/admin/media')
  })

  it('render_ShouldPlaceRetrievalVocabularyGroupAfterOrganization_WhenAdminIsSignedIn', async () => {
    givenSignedInAdmin(new StubApiServer()).install()

    renderAppRoute('/admin/khong-co-trang-nay')

    const nav = await screen.findByRole('navigation', { name: 'Điều hướng quản trị' })
    const groups = within(nav)
      .getAllByText(/^(Nội dung|Tổ chức|Từ vựng truy hồi)$/)
      .map((group) => group.textContent)
    expect(groups).toEqual(['Nội dung', 'Tổ chức', 'Từ vựng truy hồi'])
    expect(within(nav).getByRole('link', { name: 'Concept' })).toHaveAttribute('href', '/admin/concepts')
  })

  it('navigate_ShouldOpenConceptManagement_WhenConceptLinkIsClicked', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept())))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/admin/khong-co-trang-nay')
    const link = await screen.findByRole('link', { name: 'Concept' })
    expect(link).not.toHaveAttribute('aria-current')

    await user.click(link)

    expect(await screen.findByRole('heading', { level: 1, name: 'Concept' })).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/admin/concepts')
    expect(screen.getByRole('link', { name: 'Concept' })).toHaveAttribute('aria-current', 'page')
  })

  it('render_ShouldShowSidebarWithBrandNavigationAndSignOut_WhenAdminIsSignedIn', async () => {
    givenSignedInAdmin(new StubApiServer()).install()

    renderAppRoute('/admin/khong-co-trang-nay')

    const sidebar = await screen.findByRole('complementary')
    expect(within(sidebar).getByRole('link', { name: 'Ajarline · Quản trị' })).toHaveAttribute('href', '/admin/content')
    expect(within(sidebar).getByRole('navigation', { name: 'Điều hướng quản trị' })).toBeInTheDocument()
    expect(within(sidebar).getByRole('button', { name: 'Đăng xuất' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 1, name: 'Không tìm thấy trang quản trị' })).toBeInTheDocument()
  })

  it('render_ShouldNotShowSidebar_WhenVisitorIsAnonymous', async () => {
    givenAnonymousVisitor(new StubApiServer()).install()

    renderAppRoute('/admin/login')

    expect(await screen.findByLabelText('Tên đăng nhập')).toBeInTheDocument()
    expect(screen.queryByRole('complementary')).toBeNull()
  })

  it('render_ShouldKeepPageAndShowNoticeAtTopOfContent_WhenSessionHasExpired', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, problemResponse(401, 'AUTHENTICATION_REQUIRED'))
      .install()

    renderAppRoute('/admin/topics')

    const notice = await screen.findByText(/Phiên đăng nhập đã hết hạn/)
    const main = screen.getByRole('main')
    expect(main.firstElementChild).toBe(notice)
    expect(within(main).getByRole('heading', { level: 1, name: 'Topic' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Content' })).toBeInTheDocument()
  })

  it('signOut_ShouldKeepShellAndWarnInSidebar_WhenLogoutFails', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('POST', '/api/auth/v1/logout', problemResponse(500, 'INTERNAL_ERROR'))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/admin/khong-co-trang-nay')

    await user.click(await screen.findByRole('button', { name: 'Đăng xuất' }))

    const sidebar = screen.getByRole('complementary')
    expect(await within(sidebar).findByRole('alert')).toHaveTextContent('Không đăng xuất được do lỗi kết nối.')
    expect(within(sidebar).getByRole('button', { name: 'Đăng xuất' })).toBeEnabled()
    expect(screen.getByTestId('location')).toHaveTextContent('/admin/khong-co-trang-nay')
  })
})
