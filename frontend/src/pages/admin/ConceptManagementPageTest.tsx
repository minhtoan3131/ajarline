import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { renderAppRoute } from '../../app/testsupport/renderAppRoute'
import { CSRF_TOKEN, givenAnonymousVisitor, givenSignedInAdmin } from '../../features/admin-auth/fixture/adminSessionFixture'
import {
  activeConcept,
  CONCEPT_ID,
  CONCEPTS_PATH,
  conceptList,
  conceptPath,
  holdRequestsTo,
  inactiveConcept,
} from '../../features/admin-vocabulary/fixture/conceptAdminFixture'
import { jsonResponse, problemResponse, StubApiServer } from '../../shared/api/testsupport/StubApiServer'

const ROUTE = '/admin/concepts'

type User = ReturnType<typeof userEvent.setup>

async function openCreateForm(user: User) {
  await user.click(await screen.findByRole('button', { name: 'Tạo Concept' }))
}

async function fillCreateForm(user: User, values: { key: string; displayName: string; description?: string }) {
  await user.type(screen.getByLabelText('Key'), values.key)
  await user.type(screen.getByLabelText('Tên'), values.displayName)
  if (values.description !== undefined) {
    await user.type(screen.getByLabelText('Mô tả'), values.description)
  }
}

/** Adds one row and types the text into the last row. */
async function addExpression(user: User, text: string) {
  await user.click(screen.getByRole('button', { name: 'Thêm expression' }))
  const inputs = screen.getAllByLabelText(/^Expression \d+$/)
  await user.type(inputs[inputs.length - 1], text)
}

function expressionTexts(): string[] {
  return screen.queryAllByLabelText(/^Expression \d+$/).map((input) => (input as HTMLInputElement).value)
}

describe('ConceptManagementPage', () => {
  it('render_ShouldRedirectToLogin_WhenSessionIsAnonymous', async () => {
    givenAnonymousVisitor(new StubApiServer()).install()

    renderAppRoute(ROUTE)

    expect(await screen.findByLabelText('Tên đăng nhập')).toBeInTheDocument()
    expect(screen.getByTestId('location')).toHaveTextContent('/admin/login')
  })

  it('render_ShouldListEveryConceptInServerOrder_WhenConceptsExist', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept(), inactiveConcept())))
      .install()

    renderAppRoute(ROUTE)

    const rows = await screen.findAllByRole('row')
    expect(rows).toHaveLength(3)
    const first = within(rows[1]).getAllByRole('cell')
    expect(first[0]).toHaveTextContent('thread')
    expect(first[1]).toHaveTextContent('Thread')
    expect(first[2]).toHaveTextContent('Đang bật')
    expect(first[3]).toHaveTextContent('3')
    const second = within(rows[2]).getAllByRole('cell')
    expect(second[0]).toHaveTextContent('spring-boot')
    expect(second[1]).toHaveTextContent('Spring Boot')
    expect(second[2]).toHaveTextContent('Đã tắt')
    expect(second[3]).toHaveTextContent('0')
  })

  it('render_ShouldKeepTableRolesExplicit_WhenCssTurnsTheTableIntoBlocksOnNarrowScreens', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept())))
      .install()

    renderAppRoute(ROUTE)

    const table = await screen.findByRole('table', { name: 'Danh sách Concept' })
    expect(table).toHaveAttribute('role', 'table')
    expect(table.querySelector('thead')).toHaveAttribute('role', 'rowgroup')
    expect(table.querySelector('tbody')).toHaveAttribute('role', 'rowgroup')
    expect(Array.from(table.querySelectorAll('tr')).every((row) => row.getAttribute('role') === 'row')).toBe(true)
    expect(Array.from(table.querySelectorAll('th')).every((cell) => cell.getAttribute('role') === 'columnheader')).toBe(true)
    expect(Array.from(table.querySelectorAll('td')).every((cell) => cell.getAttribute('role') === 'cell')).toBe(true)
  })

  it('render_ShouldShowEmptyMessage_WhenNoConceptExists', async () => {
    givenSignedInAdmin(new StubApiServer()).on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList())).install()

    renderAppRoute(ROUTE)

    expect(await screen.findByText(/Chưa có Concept nào/)).toBeInTheDocument()
    expect(screen.queryByRole('table')).toBeNull()
  })

  it('render_ShouldOfferRetryAndNotSayEmpty_WhenListCannotBeLoaded', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, problemResponse(500, 'INTERNAL_ERROR'), jsonResponse(200, conceptList(activeConcept())))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    expect(await screen.findByRole('alert')).toHaveTextContent('Không tải được danh sách Concept')
    expect(screen.queryByText(/Chưa có Concept nào/)).toBeNull()

    await user.click(screen.getByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByRole('table', { name: 'Danh sách Concept' })).toBeInTheDocument()
    expect(api.requestsTo('GET', CONCEPTS_PATH)).toHaveLength(2)
  })

  it('render_ShouldExplainConceptIsRetrievalVocabulary_WhenPageOpens', async () => {
    givenSignedInAdmin(new StubApiServer()).on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList())).install()

    renderAppRoute(ROUTE)

    expect(await screen.findByText(/từ vựng truy hồi, không phải Topic/)).toBeInTheDocument()
    expect(screen.getByRole('heading', { level: 1, name: 'Concept' })).toBeInTheDocument()
  })
})

describe('ConceptManagementPage create form', () => {
  it('create_ShouldSendFullPayloadAndReloadList_WhenFormIsValid', async () => {
    const created = activeConcept()
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList()), jsonResponse(200, conceptList(created)))
      .on('POST', CONCEPTS_PATH, jsonResponse(201, created, { Location: conceptPath(created.id) }))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { key: 'thread', displayName: 'Thread', description: 'Luồng thực thi trong chương trình.' })
    await addExpression(user, 'multithreading')
    await addExpression(user, 'đa luồng')

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await screen.findByText('Đã tạo Concept.')).toBeInTheDocument()
    const [create] = api.requestsTo('POST', CONCEPTS_PATH)
    expect(create.body).toEqual({
      key: 'thread',
      displayName: 'Thread',
      description: 'Luồng thực thi trong chương trình.',
      active: true,
      expressions: [
        { expression: 'multithreading', languageHint: null, autoExpand: false },
        { expression: 'đa luồng', languageHint: null, autoExpand: false },
      ],
    })
    expect(create.headers.get('X-CSRF-TOKEN')).toBe(CSRF_TOKEN.token)
    expect(await screen.findByRole('table', { name: 'Danh sách Concept' })).toHaveTextContent('Thread')
    expect(screen.queryByLabelText('Key')).toBeNull()
    expect(api.requestsTo('GET', CONCEPTS_PATH)).toHaveLength(2)
  })

  it('create_ShouldSendNullDescription_WhenDescriptionIsEmpty', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList()))
      .on('POST', CONCEPTS_PATH, jsonResponse(201, inactiveConcept()))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { key: 'spring-boot', displayName: 'Spring Boot' })

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    await screen.findByText('Đã tạo Concept.')
    expect(api.requestsTo('POST', CONCEPTS_PATH)[0].body).toEqual({
      key: 'spring-boot',
      displayName: 'Spring Boot',
      description: null,
      active: true,
      expressions: [],
    })
  })

  it('create_ShouldSendInactiveConcept_WhenActiveBoxIsCleared', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList()))
      .on('POST', CONCEPTS_PATH, jsonResponse(201, inactiveConcept()))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { key: 'spring-boot', displayName: 'Spring Boot' })

    await user.click(screen.getByLabelText('Concept đang bật'))
    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    await screen.findByText('Đã tạo Concept.')
    expect(api.requestsTo('POST', CONCEPTS_PATH)[0].body).toMatchObject({ active: false })
  })

  it('create_ShouldSendChosenLanguageAndAutoExpand_WhenRowIsChanged', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList()))
      .on('POST', CONCEPTS_PATH, jsonResponse(201, activeConcept()))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { key: 'thread', displayName: 'Thread' })
    await addExpression(user, 'đa luồng')

    await user.selectOptions(screen.getByLabelText('Ngôn ngữ của expression 1'), 'vi')
    await user.click(screen.getByLabelText('Tự mở rộng expression 1'))
    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    await screen.findByText('Đã tạo Concept.')
    expect(api.requestsTo('POST', CONCEPTS_PATH)[0].body).toMatchObject({
      expressions: [{ expression: 'đa luồng', languageHint: 'vi', autoExpand: true }],
    })
  })

  it('create_ShouldShowNoNoticeAndLockButtons_WhileRequestIsRunning', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList()))
      .on('POST', CONCEPTS_PATH, jsonResponse(201, activeConcept()))
      .install()
    const release = holdRequestsTo('POST')
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { key: 'thread', displayName: 'Thread' })

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await screen.findByRole('button', { name: 'Đang tạo…' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Hủy' })).toBeDisabled()
    expect(screen.queryByText('Đã tạo Concept.')).toBeNull()
    release()
    expect(await screen.findByText('Đã tạo Concept.')).toBeInTheDocument()
    expect(api.requestsTo('POST', CONCEPTS_PATH)).toHaveLength(1)
  })

  it('create_ShouldShowErrorUnderKeyAndKeepInput_WhenKeyIsTaken', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList()))
      .on('POST', CONCEPTS_PATH, problemResponse(409, 'CONCEPT_KEY_CONFLICT'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { key: 'thread', displayName: 'Thread', description: 'Mô tả' })
    await addExpression(user, 'multithreading')
    await addExpression(user, 'đa luồng')

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await screen.findByText('Lỗi: Key này đã được Concept khác sử dụng.')).toBeInTheDocument()
    expect(screen.getByLabelText('Key')).toHaveAttribute('aria-invalid', 'true')
    expect(screen.getByLabelText('Key')).toHaveValue('thread')
    expect(screen.getByLabelText('Tên')).toHaveValue('Thread')
    expect(screen.getByLabelText('Mô tả')).toHaveValue('Mô tả')
    expect(expressionTexts()).toEqual(['multithreading', 'đa luồng'])
    expect(api.requestsTo('GET', CONCEPTS_PATH)).toHaveLength(1)
  })

  it('create_ShouldExplainDuplicateAndKeepInput_WhenExpressionsRepeatAfterNormalizing', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList()))
      .on('POST', CONCEPTS_PATH, problemResponse(422, 'DUPLICATE_CONCEPT_EXPRESSION'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { key: 'thread', displayName: 'Thread' })
    await addExpression(user, 'Thread')
    await addExpression(user, ' thread ')

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('trùng nhau sau khi chuẩn hoá')
    expect(alert).toHaveTextContent('giữ mỗi cách nói một lần')
    expect(expressionTexts()).toEqual(['Thread', ' thread '])
    expect(screen.getByLabelText('Key')).toHaveValue('thread')
  })

  it('create_ShouldExplainLimitsAndKeepInput_WhenValidationFails', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList()))
      .on('POST', CONCEPTS_PATH, problemResponse(422, 'VALIDATION_FAILED'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { key: 'khong hop le', displayName: 'Thread' })

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Giá trị chưa hợp lệ')
    expect(screen.getByLabelText('Key')).toHaveValue('khong hop le')
    expect(screen.getByText('Có thay đổi chưa lưu')).toBeInTheDocument()
  })

  it('create_ShouldKeepInputAndAllowRetry_WhenServerFails', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList()))
      .on('POST', CONCEPTS_PATH, problemResponse(500, 'INTERNAL_ERROR'), jsonResponse(201, activeConcept()))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { key: 'thread', displayName: 'Thread' })
    await addExpression(user, 'đa luồng')

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Không kết nối được máy chủ')
    expect(screen.getByLabelText('Key')).toHaveValue('thread')
    expect(expressionTexts()).toEqual(['đa luồng'])

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await screen.findByText('Đã tạo Concept.')).toBeInTheDocument()
    expect(api.requestsTo('POST', CONCEPTS_PATH)).toHaveLength(2)
  })

  it('create_ShouldKeepFormAndWarn_WhenSessionHasExpired', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList()))
      .on('POST', CONCEPTS_PATH, problemResponse(401, 'AUTHENTICATION_REQUIRED'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { key: 'thread', displayName: 'Thread' })

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await screen.findByText('Phiên đăng nhập đã hết nên thao tác chưa được thực hiện.')).toBeInTheDocument()
    expect(screen.getByText(/Phiên đăng nhập đã hết hạn/)).toBeInTheDocument()
    expect(screen.getByLabelText('Key')).toHaveValue('thread')
    expect(screen.getByTestId('location')).toHaveTextContent(ROUTE)
  })

  it('cancel_ShouldCloseFormAndUnlockOpeners_WhenChangesAreDiscarded', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList()))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await user.type(screen.getByLabelText('Tên'), 'Tạm')
    expect(screen.getByRole('button', { name: 'Tạo Concept' })).toBeDisabled()

    await user.click(screen.getByRole('button', { name: 'Hủy' }))

    expect(screen.queryByLabelText('Tên')).toBeNull()
    expect(screen.getByRole('button', { name: 'Tạo Concept' })).toBeEnabled()
    expect(api.requestsTo('POST', CONCEPTS_PATH)).toHaveLength(0)
  })

  it('open_ShouldNotLockOpeners_WhenFormIsOpenAndUntouched', async () => {
    givenSignedInAdmin(new StubApiServer()).on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList())).install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)

    await openCreateForm(user)

    expect(screen.getByRole('button', { name: 'Tạo Concept' })).toBeEnabled()
    expect(screen.queryByText('Có thay đổi chưa lưu')).toBeNull()
  })
})

describe('ConceptManagementPage expression rows', () => {
  it('addExpression_ShouldDisableAddButton_WhenFiftyRowsExist', async () => {
    givenSignedInAdmin(new StubApiServer()).on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList())).install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)

    for (let count = 0; count < 50; count += 1) {
      await user.click(screen.getByRole('button', { name: 'Thêm expression' }))
    }

    expect(screen.getAllByLabelText(/^Expression \d+$/)).toHaveLength(50)
    expect(screen.getByRole('button', { name: 'Thêm expression' })).toBeDisabled()
    expect(screen.getByText('50/50')).toBeInTheDocument()
  }, 30_000)

  it('removeExpression_ShouldKeepTextOfOtherRows_WhenMiddleRowIsRemoved', async () => {
    givenSignedInAdmin(new StubApiServer()).on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList())).install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await addExpression(user, 'alpha')
    await addExpression(user, 'beta')
    await addExpression(user, 'gamma')

    await user.click(screen.getByRole('button', { name: 'Bỏ expression 2' }))

    expect(expressionTexts()).toEqual(['alpha', 'gamma'])
  })

  it('addExpression_ShouldStartRowWithNoLanguageAndAutoExpandOff_WhenRowIsAdded', async () => {
    givenSignedInAdmin(new StubApiServer()).on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList())).install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)

    await user.click(screen.getByRole('button', { name: 'Thêm expression' }))

    expect(screen.getByLabelText('Ngôn ngữ của expression 1')).toHaveValue('')
    expect(screen.getByLabelText('Tự mở rộng expression 1')).not.toBeChecked()
  })
})

describe('ConceptManagementPage edit form', () => {
  it('edit_ShouldOpenFormWithCurrentValuesAndReadOnlyKey_WhenEditIsClicked', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept(), inactiveConcept())))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)

    await user.click(await screen.findByRole('button', { name: 'Sửa Concept Thread' }))

    expect(screen.getByRole('heading', { level: 2, name: 'Sửa Concept' })).toBeInTheDocument()
    expect(screen.getByLabelText('Key')).toHaveValue('thread')
    expect(screen.getByLabelText('Key')).toHaveAttribute('readonly')
    expect(screen.getByText('Key đã cố định từ lúc tạo.')).toBeInTheDocument()
    expect(screen.getByLabelText('Tên')).toHaveValue('Thread')
    expect(screen.getByLabelText('Mô tả')).toHaveValue('Luồng thực thi trong chương trình.')
    expect(screen.getByLabelText('Concept đang bật')).toBeChecked()
    expect(expressionTexts()).toEqual(['multithreading', 'thread', 'đa luồng'])
    expect(screen.getByLabelText('Ngôn ngữ của expression 1')).toHaveValue('en')
    expect(screen.getByLabelText('Tự mở rộng expression 1')).toBeChecked()
    expect(screen.getByLabelText('Tự mở rộng expression 2')).not.toBeChecked()
  })

  it('save_ShouldSendOnlyEditableFieldsAndWholeExpressionSet_WhenConceptIsEdited', async () => {
    const renamed = activeConcept({ displayName: 'Luồng', active: false })
    const api = givenSignedInAdmin(new StubApiServer())
      .on(
        'GET',
        CONCEPTS_PATH,
        jsonResponse(200, conceptList(activeConcept(), inactiveConcept())),
        jsonResponse(200, conceptList(renamed, inactiveConcept())),
      )
      .on('PUT', conceptPath(CONCEPT_ID), jsonResponse(200, renamed))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Concept Thread' }))
    await user.clear(screen.getByLabelText('Tên'))
    await user.type(screen.getByLabelText('Tên'), 'Luồng')
    await user.click(screen.getByLabelText('Concept đang bật'))
    await user.click(screen.getByLabelText('Tự mở rộng expression 2'))
    await user.click(screen.getByRole('button', { name: 'Bỏ expression 3' }))

    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    expect(await screen.findByText('Đã lưu Concept.')).toBeInTheDocument()
    const [update] = api.requestsTo('PUT', conceptPath(CONCEPT_ID))
    expect(Object.keys(update.body as Record<string, unknown>).sort()).toEqual([
      'active',
      'description',
      'displayName',
      'expressions',
    ])
    expect(update.body).toEqual({
      displayName: 'Luồng',
      description: 'Luồng thực thi trong chương trình.',
      active: false,
      expressions: [
        { expression: 'multithreading', languageHint: 'en', autoExpand: true },
        { expression: 'thread', languageHint: 'technical', autoExpand: true },
      ],
    })
    expect(update.headers.get('X-CSRF-TOKEN')).toBe(CSRF_TOKEN.token)
    expect(await screen.findByRole('button', { name: 'Sửa Concept Luồng' })).toBeInTheDocument()
    expect(screen.queryByLabelText('Key')).toBeNull()
    expect(api.requestsTo('GET', CONCEPTS_PATH)).toHaveLength(2)
  })

  it('save_ShouldSendNullDescriptionAndNullLanguage_WhenTheyAreCleared', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept())))
      .on('PUT', conceptPath(CONCEPT_ID), jsonResponse(200, activeConcept({ description: null })))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Concept Thread' }))
    await user.clear(screen.getByLabelText('Mô tả'))
    await user.selectOptions(screen.getByLabelText('Ngôn ngữ của expression 1'), '')

    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    await screen.findByText('Đã lưu Concept.')
    expect(api.requestsTo('PUT', conceptPath(CONCEPT_ID))[0].body).toMatchObject({
      description: null,
      expressions: [{ languageHint: null }, {}, {}],
    })
  })

  it('save_ShouldShowNoNoticeAndLockButtons_WhileRequestIsRunning', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept())))
      .on('PUT', conceptPath(CONCEPT_ID), jsonResponse(200, activeConcept()))
      .install()
    const release = holdRequestsTo('PUT')
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Concept Thread' }))

    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    expect(await screen.findByRole('button', { name: 'Đang lưu…' })).toBeDisabled()
    expect(screen.queryByText('Đã lưu Concept.')).toBeNull()
    release()
    expect(await screen.findByText('Đã lưu Concept.')).toBeInTheDocument()
    expect(api.requestsTo('PUT', conceptPath(CONCEPT_ID))).toHaveLength(1)
  })

  it('save_ShouldKeepFormAndOldListValues_WhenServerRejectsTheEdit', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept())))
      .on('PUT', conceptPath(CONCEPT_ID), problemResponse(422, 'DUPLICATE_CONCEPT_EXPRESSION'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Concept Thread' }))
    await user.clear(screen.getByLabelText('Tên'))
    await user.type(screen.getByLabelText('Tên'), 'Tên mới')

    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('trùng nhau sau khi chuẩn hoá')
    expect(screen.getByLabelText('Tên')).toHaveValue('Tên mới')
    expect(expressionTexts()).toEqual(['multithreading', 'thread', 'đa luồng'])
    const table = screen.getByRole('table', { name: 'Danh sách Concept' })
    expect(table).toHaveTextContent('Thread')
    expect(table).not.toHaveTextContent('Tên mới')
  })

  it('save_ShouldCloseFormAndReloadList_WhenConceptNoLongerExists', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept())), jsonResponse(200, conceptList()))
      .on('PUT', conceptPath(CONCEPT_ID), problemResponse(404, 'CONCEPT_NOT_FOUND'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Concept Thread' }))
    await user.type(screen.getByLabelText('Tên'), ' mới')

    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('không còn tồn tại')
    expect(screen.queryByLabelText('Key')).toBeNull()
    expect(await screen.findByText(/Chưa có Concept nào/)).toBeInTheDocument()
    expect(api.requestsTo('GET', CONCEPTS_PATH)).toHaveLength(2)
  })

  it('save_ShouldAskToRepeatAndRenewToken_WhenCsrfProofIsInvalid', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept())))
      .on('PUT', conceptPath(CONCEPT_ID), problemResponse(403, 'CSRF_INVALID'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Concept Thread' }))
    await user.type(screen.getByLabelText('Tên'), ' mới')

    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Phiên làm việc vừa được làm mới')
    await waitFor(() => expect(api.requestsTo('GET', '/api/auth/v1/csrf')).toHaveLength(2))
    expect(screen.getByLabelText('Tên')).toHaveValue('Thread mới')
  })

  it('edit_ShouldLockRowButtonsUntilCancel_WhenFormHasUnsavedChanges', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept(), inactiveConcept())))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Concept Thread' }))
    expect(screen.getByRole('button', { name: 'Sửa Concept Spring Boot' })).toBeEnabled()

    await user.type(screen.getByLabelText('Tên'), ' mới')

    expect(screen.getByRole('button', { name: 'Sửa Concept Spring Boot' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Tạo Concept' })).toBeDisabled()

    await user.click(screen.getByRole('button', { name: 'Hủy' }))

    expect(screen.getByRole('button', { name: 'Sửa Concept Spring Boot' })).toBeEnabled()
    expect(screen.getByRole('button', { name: 'Tạo Concept' })).toBeEnabled()
  })
})

describe('ConceptManagementPage delete', () => {
  it('delete_ShouldAskForConfirmationBeforeSending_WhenDeleteIsClicked', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept())))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Concept Thread' }))

    await user.click(screen.getByRole('button', { name: 'Xóa Concept' }))

    const question = screen.getByRole('group', { name: 'Xác nhận xóa Concept' })
    expect(question).toHaveTextContent('Xóa Concept “Thread”?')
    expect(question).toHaveTextContent('expression')
    expect(api.requestsTo('DELETE', conceptPath(CONCEPT_ID))).toHaveLength(0)

    await user.click(screen.getByRole('button', { name: 'Giữ lại' }))

    expect(screen.getByRole('button', { name: 'Xóa Concept' })).toBeInTheDocument()
    expect(api.requestsTo('DELETE', conceptPath(CONCEPT_ID))).toHaveLength(0)
  })

  it('delete_ShouldRemoveConceptFromList_WhenServerReturnsNoContent', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on(
        'GET',
        CONCEPTS_PATH,
        jsonResponse(200, conceptList(activeConcept(), inactiveConcept())),
        jsonResponse(200, conceptList(inactiveConcept())),
      )
      .on('DELETE', conceptPath(CONCEPT_ID), { status: 204 })
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Concept Thread' }))
    await user.click(screen.getByRole('button', { name: 'Xóa Concept' }))

    await user.click(screen.getByRole('button', { name: 'Xác nhận xóa' }))

    expect(await screen.findByText('Đã xóa Concept.')).toBeInTheDocument()
    const [removal] = api.requestsTo('DELETE', conceptPath(CONCEPT_ID))
    expect(removal.headers.get('X-CSRF-TOKEN')).toBe(CSRF_TOKEN.token)
    expect(removal.body).toBeUndefined()
    await waitFor(() => expect(screen.queryByRole('button', { name: 'Sửa Concept Thread' })).toBeNull())
    expect(screen.getByRole('button', { name: 'Sửa Concept Spring Boot' })).toBeInTheDocument()
    expect(screen.queryByLabelText('Key')).toBeNull()
    expect(api.requestsTo('GET', CONCEPTS_PATH)).toHaveLength(2)
  })

  it('delete_ShouldDisableButtonAndSendOnce_WhileRequestIsRunning', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept())))
      .on('DELETE', conceptPath(CONCEPT_ID), { status: 204 })
      .install()
    const release = holdRequestsTo('DELETE')
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Concept Thread' }))
    await user.click(screen.getByRole('button', { name: 'Xóa Concept' }))

    await user.click(screen.getByRole('button', { name: 'Xác nhận xóa' }))

    expect(await screen.findByRole('button', { name: 'Đang xóa…' })).toBeDisabled()
    expect(screen.queryByRole('button', { name: 'Xác nhận xóa' })).toBeNull()
    expect(screen.queryByText('Đã xóa Concept.')).toBeNull()
    release()
    expect(await screen.findByText('Đã xóa Concept.')).toBeInTheDocument()
    expect(api.requestsTo('DELETE', conceptPath(CONCEPT_ID))).toHaveLength(1)
  })

  it('delete_ShouldCloseFormAndReloadList_WhenConceptNoLongerExists', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept())), jsonResponse(200, conceptList()))
      .on('DELETE', conceptPath(CONCEPT_ID), problemResponse(404, 'CONCEPT_NOT_FOUND'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Concept Thread' }))
    await user.click(screen.getByRole('button', { name: 'Xóa Concept' }))

    await user.click(screen.getByRole('button', { name: 'Xác nhận xóa' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('không còn tồn tại')
    expect(screen.queryByLabelText('Key')).toBeNull()
    expect(await screen.findByText(/Chưa có Concept nào/)).toBeInTheDocument()
    expect(api.requestsTo('GET', CONCEPTS_PATH)).toHaveLength(2)
  })

  it('delete_ShouldKeepFormAndNotSayDeleted_WhenServerFails', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept())))
      .on('DELETE', conceptPath(CONCEPT_ID), problemResponse(500, 'INTERNAL_ERROR'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Concept Thread' }))
    await user.click(screen.getByRole('button', { name: 'Xóa Concept' }))

    await user.click(screen.getByRole('button', { name: 'Xác nhận xóa' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Không kết nối được máy chủ')
    expect(screen.queryByText('Đã xóa Concept.')).toBeNull()
    expect(screen.getByLabelText('Key')).toHaveValue('thread')
    expect(screen.getByRole('button', { name: 'Xóa Concept' })).toBeEnabled()
    expect(screen.getByRole('table', { name: 'Danh sách Concept' })).toHaveTextContent('Thread')
    expect(api.requestsTo('GET', CONCEPTS_PATH)).toHaveLength(1)
  })
})

describe('ConceptManagementPage dialog', () => {
  it('open_ShouldShowCreateFormInNamedDialogAndFocusKey_WhenCreateIsClicked', async () => {
    givenSignedInAdmin(new StubApiServer()).on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList())).install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)

    await openCreateForm(user)

    const dialog = screen.getByRole('dialog', { name: 'Concept mới' })
    expect(within(dialog).getByLabelText('Key')).toHaveFocus()
    expect(screen.getAllByRole('heading', { level: 2 })).toHaveLength(1)
  })

  it('open_ShouldFocusNameField_WhenEditIsClickedBecauseKeyIsReadOnly', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept())))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)

    await user.click(await screen.findByRole('button', { name: 'Sửa Concept Thread' }))

    const dialog = screen.getByRole('dialog', { name: 'Sửa Concept' })
    expect(within(dialog).getByLabelText('Tên')).toHaveFocus()
  })

  it('close_ShouldDiscardChangesAndSendNothing_WhenEscapeIsPressed', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList(activeConcept())))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await user.click(await screen.findByRole('button', { name: 'Sửa Concept Thread' }))
    await user.type(screen.getByLabelText('Tên'), ' mới')

    await user.keyboard('{Escape}')

    expect(screen.queryByRole('dialog')).toBeNull()
    expect(api.requestsTo('PUT', conceptPath(CONCEPT_ID))).toHaveLength(0)
    await user.click(screen.getByRole('button', { name: 'Sửa Concept Thread' }))
    expect(screen.getByLabelText('Tên')).toHaveValue('Thread')
  })

  it('close_ShouldCloseDialogWithoutRequest_WhenCloseButtonIsClicked', async () => {
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList()))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await user.type(screen.getByLabelText('Key'), 'thread')

    await user.click(screen.getByRole('button', { name: 'Đóng' }))

    expect(screen.queryByRole('dialog')).toBeNull()
    expect(api.requestsTo('POST', CONCEPTS_PATH)).toHaveLength(0)
  })

  it('close_ShouldKeepDialogAndTypedTextIncludingRows_WhenBackdropIsPressed', async () => {
    givenSignedInAdmin(new StubApiServer()).on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList())).install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await user.type(screen.getByLabelText('Key'), 'thread')
    await addExpression(user, 'đa luồng')
    const backdrop = screen.getByRole('dialog').parentElement as HTMLElement

    await user.click(backdrop)

    expect(screen.getByRole('dialog', { name: 'Concept mới' })).toBeInTheDocument()
    expect(screen.getByLabelText('Key')).toHaveValue('thread')
    expect(expressionTexts()).toEqual(['đa luồng'])
  })

  it('save_ShouldShowFailureInsideDialogOnly_WhenServerRejects', async () => {
    givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList()))
      .on('POST', CONCEPTS_PATH, problemResponse(422, 'VALIDATION_FAILED'))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { key: 'khong hop le', displayName: 'Thread' })
    const dialog = screen.getByRole('dialog')

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await within(dialog).findByRole('alert')).toHaveTextContent('Giá trị chưa hợp lệ')
    expect(screen.getAllByRole('alert')).toHaveLength(1)
    expect(within(dialog).getByLabelText('Key')).toHaveValue('khong hop le')
  })

  it('save_ShouldCloseDialogAndShowNoticeOnPage_WhenConceptIsCreated', async () => {
    const created = activeConcept()
    givenSignedInAdmin(new StubApiServer())
      .on('GET', CONCEPTS_PATH, jsonResponse(200, conceptList()), jsonResponse(200, conceptList(created)))
      .on('POST', CONCEPTS_PATH, jsonResponse(201, created))
      .install()
    const user = userEvent.setup()
    renderAppRoute(ROUTE)
    await openCreateForm(user)
    await fillCreateForm(user, { key: 'thread', displayName: 'Thread' })

    await user.click(screen.getByRole('button', { name: 'Tạo' }))

    expect(await screen.findByText('Đã tạo Concept.')).toBeInTheDocument()
    expect(screen.queryByRole('dialog')).toBeNull()
    expect(document.body).not.toHaveClass('scroll-locked')
  })
})
