import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { renderAppRoute } from '../../app/testsupport/renderAppRoute'
import { FIRST_MEDIA_PAGE_PATH, mediaPage, rasterMedia } from '../../features/admin-media/fixture/mediaAdminFixture'
import {
  draftSeries,
  givenSeriesEditorSession,
  SERIES_ID,
  SERIES_PATH,
  seriesHeaders,
} from '../../features/admin-learning/fixture/learningAdminFixture'
import { jsonResponse, StubApiServer } from '../../shared/api/testsupport/StubApiServer'
import { toMediaRef } from '../../shared/media/mediaRef'

describe('SeriesEditorPage cover', () => {
  it('save_ShouldSendTheIdOfTheChosenImage_WhenACoverIsPickedAndSaved', async () => {
    const image = rasterMedia()
    const loaded = draftSeries()
    const saved = draftSeries({ revision: 2, coverMediaId: image.id, cover: toMediaRef(image) })
    const api = givenSeriesEditorSession(new StubApiServer())
      .on('GET', SERIES_PATH, jsonResponse(200, loaded, seriesHeaders(loaded)))
      .on('GET', FIRST_MEDIA_PAGE_PATH, jsonResponse(200, mediaPage(image)))
      .on('PUT', SERIES_PATH, jsonResponse(200, saved, seriesHeaders(saved)))
      .install()
    const user = userEvent.setup()
    renderAppRoute(`/admin/series/${SERIES_ID}`)

    await user.click(await screen.findByRole('button', { name: 'Chọn ảnh' }))
    const dialog = await screen.findByRole('dialog', { name: 'Chọn ảnh' })
    await user.click(await within(dialog).findByRole('button', { name: 'Chọn ảnh: Bàn làm việc có đèn' }))
    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    expect(await screen.findByText('Đã lưu.')).toBeInTheDocument()
    expect(api.requestsTo('PUT', SERIES_PATH)[0].body).toMatchObject({ coverMediaId: image.id })
  })
})
