import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { renderAppRoute } from '../../app/testsupport/renderAppRoute'
import { FIRST_MEDIA_PAGE_PATH, mediaPage, rasterMedia } from '../../features/admin-media/fixture/mediaAdminFixture'
import { MEDIA_MISSING_MESSAGE } from '../../features/admin-media/model/mediaFieldError'
import { draftNews, givenNewsEditorSession, newsHeaders, NEWS_ID, NEWS_PATH } from '../../features/admin-news/fixture/newsAdminFixture'
import { jsonResponse, problemResponse, StubApiServer } from '../../shared/api/testsupport/StubApiServer'
import { toMediaRef } from '../../shared/media/mediaRef'

const EDIT_ROUTE = `/admin/news/${NEWS_ID}`

describe('NewsEditorPage cover', () => {
  it('save_ShouldSendTheIdOfTheChosenImage_WhenACoverIsPickedAndSaved', async () => {
    const image = rasterMedia()
    const loaded = draftNews()
    const saved = draftNews({ revision: 2, coverMediaId: image.id, cover: toMediaRef(image) })
    const api = givenNewsEditorSession(new StubApiServer())
      .on('GET', NEWS_PATH, jsonResponse(200, loaded, newsHeaders(loaded)))
      .on('GET', FIRST_MEDIA_PAGE_PATH, jsonResponse(200, mediaPage(image)))
      .on('PUT', NEWS_PATH, jsonResponse(200, saved, newsHeaders(saved)))
      .install()
    const user = userEvent.setup()
    renderAppRoute(EDIT_ROUTE)

    await user.click(await screen.findByRole('button', { name: 'Chọn ảnh' }))
    const dialog = await screen.findByRole('dialog', { name: 'Chọn ảnh' })
    await user.click(await within(dialog).findByRole('button', { name: 'Chọn ảnh: Bàn làm việc có đèn' }))
    expect(await screen.findByRole('button', { name: 'Đổi ảnh' })).toBeInTheDocument()
    expect(api.requestsTo('PUT', NEWS_PATH)).toHaveLength(0)

    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    expect(await screen.findByText('Đã lưu.')).toBeInTheDocument()
    const [update] = api.requestsTo('PUT', NEWS_PATH)
    expect(update.body).toMatchObject({ coverMediaId: image.id })
  })

  it('save_ShouldSendNullCover_WhenTheImageIsRemoved', async () => {
    const image = rasterMedia()
    const loaded = draftNews({ coverMediaId: image.id, cover: toMediaRef(image) })
    const saved = draftNews({ revision: 2 })
    const api = givenNewsEditorSession(new StubApiServer())
      .on('GET', NEWS_PATH, jsonResponse(200, loaded, newsHeaders(loaded)))
      .on('PUT', NEWS_PATH, jsonResponse(200, saved, newsHeaders(saved)))
      .install()
    const user = userEvent.setup()
    renderAppRoute(EDIT_ROUTE)

    await user.click(await screen.findByRole('button', { name: 'Bỏ ảnh' }))
    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    await waitFor(() => expect(api.requestsTo('PUT', NEWS_PATH)).toHaveLength(1))
    expect(api.requestsTo('PUT', NEWS_PATH)[0].body).toMatchObject({ coverMediaId: null })
  })

  it('save_ShouldSendTheSameCoverBack_WhenTheFormIsUnchanged', async () => {
    const image = rasterMedia()
    const loaded = draftNews({ coverMediaId: image.id, cover: toMediaRef(image) })
    const api = givenNewsEditorSession(new StubApiServer())
      .on('GET', NEWS_PATH, jsonResponse(200, loaded, newsHeaders(loaded)))
      .on('PUT', NEWS_PATH, jsonResponse(200, loaded, newsHeaders(loaded)))
      .install()
    const user = userEvent.setup()
    renderAppRoute(EDIT_ROUTE)

    await user.click(await screen.findByRole('button', { name: 'Lưu' }))

    await waitFor(() => expect(api.requestsTo('PUT', NEWS_PATH)).toHaveLength(1))
    expect(api.requestsTo('PUT', NEWS_PATH)[0].body).toMatchObject({ coverMediaId: image.id })
  })

  it('save_ShouldDropTheImageAndKeepTheText_WhenTheServerSaysTheImageIsGone', async () => {
    const image = rasterMedia()
    const loaded = draftNews({ coverMediaId: image.id, cover: toMediaRef(image) })
    givenNewsEditorSession(new StubApiServer())
      .on('GET', NEWS_PATH, jsonResponse(200, loaded, newsHeaders(loaded)))
      .on(
        'PUT',
        NEWS_PATH,
        problemResponse(422, 'VALIDATION_FAILED', {
          errors: [{ field: 'coverMediaId', code: 'MEDIA_NOT_FOUND', message: 'Image not found.' }],
        }),
      )
      .install()
    const user = userEvent.setup()
    renderAppRoute(EDIT_ROUTE)
    await user.type(await screen.findByLabelText('Tiêu đề'), ' (sửa)')

    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    expect(await screen.findByText(`Lỗi: ${MEDIA_MISSING_MESSAGE}`)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Chọn ảnh' })).toBeInTheDocument()
    expect(screen.getByLabelText('Tiêu đề')).toHaveValue('Spring Boot 4.1 ra mắt (sửa)')
  })
})
