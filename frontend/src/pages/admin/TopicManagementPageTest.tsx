import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { renderAppRoute } from '../../app/testsupport/renderAppRoute'
import { CSRF_TOKEN, givenAnonymousVisitor, givenSignedInAdmin } from '../../features/admin-auth/fixture/adminSessionFixture'
import {
  activeTopic,
  inactiveTopic,
  TOPIC_ID,
  TOPICS_PATH,
  topicList,
  topicPath,
} from '../../features/admin-topics/fixture/topicAdminFixture'
import { jsonResponse, problemResponse, StubApiServer } from '../../shared/api/testsupport/StubApiServer'

const ROUTE = '/admin/topics'

type User = ReturnType<typeof userEvent.setup>

async function openCreateForm(user: User) {
  await user.click(await screen.findByRole('button', { name: 'Tạo Topic' }))
}

async function fillCreateForm(user: User, values: { slug: string; name: string; description?: string }) {
  await user.type(screen.getByLabelText('Slug'), values.slug)
  await user.type(screen.getByLabelText('Tên'), values.name)
  if (values.description !== undefined) {
    await user.type(screen.getByLabelText('Mô tả'), values.description)
  }
}

describe('TopicManagementPage', () => {
  it('render_ShouldRedirectToLogin_WhenSessionIsAnonymous', async () => {
    givenAnonymousVisitor(new StubApiServer()).install()

    renderAppRoute(ROUTE)

    expect(await screen.findByLabelText('Tên đăng nhập')).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/admin/login')
  })

  it('render_ShouldListEveryTopicInServerOrder_WhenTopicsExist', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList(activeTopic(), inactiveTopic())))
      .install()

    renderAppRoute(ROUTE)

    const rows = await screen.findAllByRole('row')
    expect(rows).toHaveLength(3)
    expect(rows[1]).toHaveTextContent('Java')
    expect(rows[1]).toHaveTextContent('java')
    expect(rows[1]).toHaveTextContent('Ngôn ngữ và nền tảng Java.')
    expect(rows[1]).toHaveTextContent('Đang bật')
    expect(rows[2]).toHaveTextContent('Spring')
    expect(rows[2]).toHaveTextContent('Không có mô tả.')
    expect(rows[2]).toHaveTextContent('Đã tắt')
  })

  it('render_ShouldKeepTableRolesExplicit_WhenCssTurnsTheTableIntoBlocksOnNarrowScreens', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList(activeTopic())))
      .install()

    renderAppRoute(ROUTE)

    const table = await screen.findByRole('table', { name: 'Danh sách Topic' })
    expect(table).toHaveAttribute('role', 'table')
    expect(table.querySelector('thead')).toHaveAttribute('role', 'rowgroup')
    expect(table.querySelector('tbody')).toHaveAttribute('role', 'rowgroup')
    expect(Array.from(table.querySelectorAll('tr')).every((row) => row.getAttribute('role') === 'row')).toBe(true)
    expect(Array.from(table.querySelectorAll('th')).every((cell) => cell.getAttribute('role') === 'columnheader')).toBe(true)
    expect(Array.from(table.querySelectorAll('td')).every((cell) => cell.getAttribute('role') === 'cell')).toBe(true)
  })

  it('render_ShouldShowEmptyMessage_WhenNoTopicExists', async () => {
    givenSignedInAdmin(new StubApiServer()).on('GET', TOPICS_PATH, jsonResponse(200, topicList())).install()

    renderAppRoute(ROUTE)

    expect(await screen.findByText('Chưa có Topic nào.')).toBeInTheDocument()
    expect(screen.queryByRole('table')).toBeNull()
  })

  it('render_ShouldOfferRetry_WhenListCannotBeLoaded', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, problemResponse(500, 'INTERNAL_ERROR'), jsonResponse(200, topicList(activeTopic())))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải được danh sách Topic')

    await user.click(screen.getByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByRole('table', { name: 'Danh sách Topic' })).toBeInTheDocument()
    expect(api.requestsTo('GET', TOPICS_PATH)).toHaveLength(2)
  })
})

describe('TopicManagementPage create form', () => {
  it('create_ShouldSendFullPayloadAndReloadList_WhenFormIsValid', async () => {
    const created = activeTopic()
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList()), jsonResponse(200, topicList(created)))
      .on('POST', TOPICS_PATH, jsonResponse(201, created, { Location: topicPath(created.id) }))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { slug: 'java', name: 'Java', description: 'Ngôn ngữ và nền tảng Java.' })

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await screen.findByText('Đã tạo Topic.')).toBeInTheDocument()
    const [create] = api.requestsTo('POST', TOPICS_PATH)
    expect(create.body).toEqual({
      slug: 'java',
      name: 'Java',
      description: 'Ngôn ngữ và nền tảng Java.',
      active: true,
      pictureMediaId: null,
    })
    expect(create.headers.get('X-CSRF-TOKEN')).toBe(CSRF_TOKEN.token)
    expect(await screen.findByRole('table', { name: 'Danh sách Topic' })).toHaveTextContent('Java')
    expect(screen.queryByLabelText('Slug')).toBeNull()
    expect(api.requestsTo('GET', TOPICS_PATH)).toHaveLength(2)
  })

  it('create_ShouldSendNullDescription_WhenDescriptionIsEmpty', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList()))
      .on('POST', TOPICS_PATH, jsonResponse(201, activeTopic({ description: null })))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { slug: 'java', name: 'Java' })

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    await screen.findByText('Đã tạo Topic.')
    expect(api.requestsTo('POST', TOPICS_PATH)[0].body).toEqual({
      slug: 'java',
      name: 'Java',
      description: null,
      active: true,
      pictureMediaId: null,
    })
  })

  it('create_ShouldSendInactiveTopic_WhenActiveBoxIsCleared', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList()))
      .on('POST', TOPICS_PATH, jsonResponse(201, activeTopic({ active: false })))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { slug: 'java', name: 'Java' })

    await user.click(screen.getByLabelText('Cho phép gán Topic này cho bài viết mới'))
    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    await screen.findByText('Đã tạo Topic.')
    expect(api.requestsTo('POST', TOPICS_PATH)[0].body).toMatchObject({ active: false })
  })

  it('create_ShouldShowErrorUnderSlugAndKeepInput_WhenSlugIsTaken', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList()))
      .on('POST', TOPICS_PATH, problemResponse(409, 'SLUG_CONFLICT'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { slug: 'java', name: 'Java' })

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await screen.findByText('Lỗi: Slug này đã được Topic khác sử dụng.')).toBeInTheDocument()
    expect(screen.getByLabelText('Slug')).toHaveAttribute('aria-invalid', 'true')
    expect(screen.getByLabelText('Slug')).toHaveValue('java')
    expect(screen.getByLabelText('Tên')).toHaveValue('Java')
    expect(api.requestsTo('GET', TOPICS_PATH)).toHaveLength(1)
  })

  it('create_ShouldExplainLimitsAndKeepInput_WhenValidationFails', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList()))
      .on('POST', TOPICS_PATH, problemResponse(422, 'VALIDATION_FAILED'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { slug: 'khong hop le', name: 'Java' })

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Giá trị chưa hợp lệ')
    expect(screen.getByLabelText('Slug')).toHaveValue('khong hop le')
    expect(screen.getByText('Có thay đổi chưa lưu')).toBeInTheDocument()
  })

  it('create_ShouldAskToRepeatAndRenewToken_WhenCsrfProofIsInvalid', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList()))
      .on('POST', TOPICS_PATH, problemResponse(403, 'CSRF_INVALID'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { slug: 'java', name: 'Java' })

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Phiên làm việc vừa được làm mới')
    await waitFor(() => expect(api.requestsTo('GET', '/api/auth/v1/csrf')).toHaveLength(2))
    expect(screen.getByLabelText('Slug')).toHaveValue('java')
  })

  it('create_ShouldKeepFormAndWarn_WhenSessionHasExpired', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList()))
      .on('POST', TOPICS_PATH, problemResponse(401, 'AUTHENTICATION_REQUIRED'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { slug: 'java', name: 'Java' })

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await screen.findByText('Phiên đăng nhập đã hết nên thao tác chưa được thực hiện.')).toBeInTheDocument()
    expect(screen.getByText(/Phiên đăng nhập đã hết hạn/)).toBeInTheDocument()
    expect(screen.getByLabelText('Slug')).toHaveValue('java')
    expect(screen.getByTestId('location')).toHaveTextContent(ROUTE)
  })

  it('cancel_ShouldCloseFormAndUnlockOpeners_WhenChangesAreDiscarded', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList()))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await user.type(screen.getByLabelText('Tên'), 'Tạm')
    expect(screen.getByRole('button', { name: 'Tạo Topic' })).toBeDisabled()

    await user.click(screen.getByRole('button', { name: 'Hủy' }))

    expect(screen.queryByLabelText('Tên')).toBeNull()
    expect(screen.getByRole('button', { name: 'Tạo Topic' })).toBeEnabled()
    expect(api.requestsTo('POST', TOPICS_PATH)).toHaveLength(0)
  })
})

describe('TopicManagementPage edit form', () => {
  it('edit_ShouldOpenFormWithCurrentValuesAndReadOnlySlug_WhenEditIsClicked', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList(activeTopic(), inactiveTopic())))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)

    await user.click(await screen.findByRole('button', { name: 'Sửa Topic Java' }))

    expect(screen.getByRole('heading', { level: 2, name: 'Sửa Topic' })).toBeInTheDocument()
    expect(screen.getByLabelText('Slug')).toHaveValue('java')
    expect(screen.getByLabelText('Slug')).toHaveAttribute('readonly')
    expect(screen.getByText('Slug đã cố định từ lúc tạo.')).toBeInTheDocument()
    expect(screen.getByLabelText('Tên')).toHaveValue('Java')
    expect(screen.getByLabelText('Mô tả')).toHaveValue('Ngôn ngữ và nền tảng Java.')
    expect(screen.getByLabelText('Cho phép gán Topic này cho bài viết mới')).toBeChecked()
  })

  it('save_ShouldSendOnlyEditableFieldsAndReloadList_WhenTopicIsEdited', async () => {
    const renamed = activeTopic({ name: 'Java Core', active: false })
    const api = givenSignedInAdmin(new StubApiServer())
      .on(
        'GET',
        TOPICS_PATH,
        jsonResponse(200, topicList(activeTopic(), inactiveTopic())),
        jsonResponse(200, topicList(renamed, inactiveTopic())),
      )
      .on('PUT', topicPath(TOPIC_ID), jsonResponse(200, renamed))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Topic Java' }))
    await user.clear(screen.getByLabelText('Tên'))
    await user.type(screen.getByLabelText('Tên'), 'Java Core')
    await user.click(screen.getByLabelText('Cho phép gán Topic này cho bài viết mới'))

    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    expect(await screen.findByText('Đã lưu Topic.')).toBeInTheDocument()
    const [update] = api.requestsTo('PUT', topicPath(TOPIC_ID))
    expect(update.body).toEqual({
      name: 'Java Core',
      description: 'Ngôn ngữ và nền tảng Java.',
      active: false,
      pictureMediaId: null,
    })
    expect(update.headers.get('X-CSRF-TOKEN')).toBe(CSRF_TOKEN.token)
    expect(await screen.findByRole('button', { name: 'Sửa Topic Java Core' })).toBeInTheDocument()
    expect(screen.queryByLabelText('Slug')).toBeNull()
    expect(api.requestsTo('GET', TOPICS_PATH)).toHaveLength(2)
  })

  it('save_ShouldSendNullDescription_WhenDescriptionIsCleared', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList(activeTopic())))
      .on('PUT', topicPath(TOPIC_ID), jsonResponse(200, activeTopic({ description: null })))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Topic Java' }))
    await user.clear(screen.getByLabelText('Mô tả'))

    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    await screen.findByText('Đã lưu Topic.')
    expect(api.requestsTo('PUT', topicPath(TOPIC_ID))[0].body).toMatchObject({ description: null })
  })

  it('save_ShouldKeepOldNameInList_WhenServerRejectsTheEdit', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList(activeTopic())))
      .on('PUT', topicPath(TOPIC_ID), problemResponse(422, 'VALIDATION_FAILED'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Topic Java' }))
    await user.clear(screen.getByLabelText('Tên'))
    await user.type(screen.getByLabelText('Tên'), 'Tên mới')

    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Giá trị chưa hợp lệ')
    expect(screen.getByLabelText('Tên')).toHaveValue('Tên mới')
    const table = screen.getByRole('table', { name: 'Danh sách Topic' })
    expect(table).toHaveTextContent('Java')
    expect(table).not.toHaveTextContent('Tên mới')
  })

  it('save_ShouldCloseFormAndReloadList_WhenTopicNoLongerExists', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList(activeTopic())), jsonResponse(200, topicList()))
      .on('PUT', topicPath(TOPIC_ID), problemResponse(404, 'TOPIC_NOT_FOUND'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Topic Java' }))
    await user.type(screen.getByLabelText('Tên'), ' mới')

    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('không còn tồn tại')
    expect(screen.queryByLabelText('Slug')).toBeNull()
    expect(await screen.findByText('Chưa có Topic nào.')).toBeInTheDocument()
    expect(api.requestsTo('GET', TOPICS_PATH)).toHaveLength(2)
  })
})

describe('TopicManagementPage delete', () => {
  it('delete_ShouldAskForConfirmationBeforeSending_WhenDeleteIsClicked', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList(activeTopic())))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Topic Java' }))

    await user.click(screen.getByRole('button', { name: 'Xóa Topic' }))

    const question = screen.getByRole('group', { name: 'Xác nhận xóa Topic' })
    expect(question).toHaveTextContent('Xóa Topic “Java”?')
    expect(api.requestsTo('DELETE', topicPath(TOPIC_ID))).toHaveLength(0)

    await user.click(screen.getByRole('button', { name: 'Giữ lại' }))

    expect(screen.getByRole('button', { name: 'Xóa Topic' })).toBeInTheDocument()
    expect(api.requestsTo('DELETE', topicPath(TOPIC_ID))).toHaveLength(0)
  })

  it('delete_ShouldRemoveTopicFromList_WhenServerReturnsNoContent', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on(
        'GET',
        TOPICS_PATH,
        jsonResponse(200, topicList(activeTopic(), inactiveTopic())),
        jsonResponse(200, topicList(inactiveTopic())),
      )
      .on('DELETE', topicPath(TOPIC_ID), { status: 204 })
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Topic Java' }))
    await user.click(screen.getByRole('button', { name: 'Xóa Topic' }))

    await user.click(screen.getByRole('button', { name: 'Xác nhận xóa' }))

    expect(await screen.findByText('Đã xóa Topic.')).toBeInTheDocument()
    const [removal] = api.requestsTo('DELETE', topicPath(TOPIC_ID))
    expect(removal.headers.get('X-CSRF-TOKEN')).toBe(CSRF_TOKEN.token)
    expect(removal.body).toBeUndefined()
    await waitFor(() => expect(screen.queryByRole('button', { name: 'Sửa Topic Java' })).toBeNull())
    expect(screen.getByRole('button', { name: 'Sửa Topic Spring' })).toBeInTheDocument()
    expect(screen.queryByLabelText('Slug')).toBeNull()
    expect(api.requestsTo('GET', TOPICS_PATH)).toHaveLength(2)
  })

  it('delete_ShouldKeepTopicAndSuggestTurningItOff_WhenTopicIsInUse', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList(activeTopic())))
      .on('DELETE', topicPath(TOPIC_ID), problemResponse(409, 'TOPIC_IN_USE'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Topic Java' }))
    await user.click(screen.getByRole('button', { name: 'Xóa Topic' }))

    await user.click(screen.getByRole('button', { name: 'Xác nhận xóa' }))

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('vẫn đang được nội dung sử dụng')
    expect(alert).toHaveTextContent('Topic được tắt chứ không bị xóa')
    expect(screen.queryByText('Đã xóa Topic.')).toBeNull()
    expect(screen.getByLabelText('Slug')).toHaveValue('java')
    expect(screen.getByRole('button', { name: 'Xóa Topic' })).toBeInTheDocument()
    expect(screen.getByRole('table', { name: 'Danh sách Topic' })).toHaveTextContent('Java')
    expect(api.requestsTo('GET', TOPICS_PATH)).toHaveLength(1)
  })

  it('delete_ShouldCloseFormAndReloadList_WhenTopicNoLongerExists', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList(activeTopic())), jsonResponse(200, topicList()))
      .on('DELETE', topicPath(TOPIC_ID), problemResponse(404, 'TOPIC_NOT_FOUND'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Topic Java' }))
    await user.click(screen.getByRole('button', { name: 'Xóa Topic' }))

    await user.click(screen.getByRole('button', { name: 'Xác nhận xóa' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('không còn tồn tại')
    expect(screen.queryByLabelText('Slug')).toBeNull()
    expect(await screen.findByText('Chưa có Topic nào.')).toBeInTheDocument()
    expect(api.requestsTo('GET', TOPICS_PATH)).toHaveLength(2)
  })
})

describe('TopicManagementPage dialog', () => {
  it('open_ShouldShowCreateFormInNamedDialogAndFocusSlug_WhenCreateIsClicked', async () => {
    givenSignedInAdmin(new StubApiServer()).on('GET', TOPICS_PATH, jsonResponse(200, topicList())).install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)

    await openCreateForm(user)

    const dialog = screen.getByRole('dialog', { name: 'Topic mới' })
    expect(within(dialog).getByLabelText('Slug')).toHaveFocus()
    expect(screen.getAllByRole('heading', { level: 2 })).toHaveLength(1)
  })

  it('open_ShouldFocusNameField_WhenEditIsClickedBecauseSlugIsReadOnly', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList(activeTopic())))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)

    await user.click(await screen.findByRole('button', { name: 'Sửa Topic Java' }))

    const dialog = screen.getByRole('dialog', { name: 'Sửa Topic' })
    expect(within(dialog).getByLabelText('Tên')).toHaveFocus()
  })

  it('close_ShouldDiscardChangesAndSendNothing_WhenEscapeIsPressed', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList(activeTopic())))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Topic Java' }))
    await user.type(screen.getByLabelText('Tên'), ' mới')

    await user.keyboard('{Escape}')

    expect(screen.queryByRole('dialog')).toBeNull()
    expect(api.requestsTo('PUT', topicPath(TOPIC_ID))).toHaveLength(0)
    await user.click(screen.getByRole('button', { name: 'Sửa Topic Java' }))
    expect(screen.getByLabelText('Tên')).toHaveValue('Java')
  })

  it('close_ShouldCloseDialogWithoutRequest_WhenCloseButtonIsClicked', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList()))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await user.type(screen.getByLabelText('Slug'), 'java')

    await user.click(screen.getByRole('button', { name: 'Đóng' }))

    expect(screen.queryByRole('dialog')).toBeNull()
    expect(api.requestsTo('POST', TOPICS_PATH)).toHaveLength(0)
  })

  it('close_ShouldKeepDialogAndTypedText_WhenBackdropIsPressed', async () => {
    givenSignedInAdmin(new StubApiServer()).on('GET', TOPICS_PATH, jsonResponse(200, topicList())).install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await user.type(screen.getByLabelText('Slug'), 'java')
    const backdrop = screen.getByRole('dialog').parentElement as HTMLElement

    await user.click(backdrop)

    expect(screen.getByRole('dialog', { name: 'Topic mới' })).toBeInTheDocument()
    expect(screen.getByLabelText('Slug')).toHaveValue('java')
  })

  it('save_ShouldShowFailureInsideDialogOnly_WhenServerRejects', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList()))
      .on('POST', TOPICS_PATH, problemResponse(422, 'VALIDATION_FAILED'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { slug: 'khong hop le', name: 'Java' })
    const dialog = screen.getByRole('dialog')

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await within(dialog).findByRole('alert')).toHaveTextContent('Giá trị chưa hợp lệ')
    expect(screen.getAllByRole('alert')).toHaveLength(1)
    expect(within(dialog).getByLabelText('Slug')).toHaveValue('khong hop le')
  })

  it('save_ShouldCloseDialogAndShowNoticeOnPage_WhenTopicIsCreated', async () => {
    const created = activeTopic()
    givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList()), jsonResponse(200, topicList(created)))
      .on('POST', TOPICS_PATH, jsonResponse(201, created))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { slug: 'java', name: 'Java' })

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await screen.findByText('Đã tạo Topic.')).toBeInTheDocument()
    expect(screen.queryByRole('dialog')).toBeNull()
    expect(document.body).not.toHaveClass('scroll-locked')
  })
})
