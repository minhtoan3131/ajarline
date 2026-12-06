import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { renderAppRoute } from '../../app/testsupport/renderAppRoute'
import { givenSignedInAdmin } from '../../features/admin-auth/fixture/adminSessionFixture'
import { FIRST_MEDIA_PAGE_PATH, mediaPage, svgMedia } from '../../features/admin-media/fixture/mediaAdminFixture'
import { MEDIA_MISSING_MESSAGE } from '../../features/admin-media/model/mediaFieldError'
import {
  activeTopic,
  TOPIC_ID,
  TOPICS_PATH,
  topicList,
  topicPath,
} from '../../features/admin-topics/fixture/topicAdminFixture'
import { jsonResponse, problemResponse, StubApiServer } from '../../shared/api/testsupport/StubApiServer'
import { toMediaRef } from '../../shared/media/mediaRef'

describe('TopicManagementPage picture', () => {
  it('save_ShouldSendTheIdOfTheChosenPicture_WhenAPictureIsPickedAndSaved', async () => {
    const image = svgMedia()
    const api = givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList(activeTopic())))
      .on('GET', FIRST_MEDIA_PAGE_PATH, jsonResponse(200, mediaPage(image)))
      .on('PUT', topicPath(TOPIC_ID), jsonResponse(200, activeTopic({ pictureMediaId: image.id, picture: toMediaRef(image) })))
      .install()
    const user = userEvent.setup()
    renderAppRoute('/admin/topics')

    await user.click(await screen.findByRole('button', { name: 'Sửa Topic Java' }))
    await user.click(screen.getByRole('button', { name: 'Chọn ảnh' }))
    const picker = await screen.findByRole('dialog', { name: 'Chọn ảnh' })
    await user.click(await within(picker).findByRole('button', { name: /^Chọn ảnh:/ }))
    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    await waitFor(() => expect(api.requestsTo('PUT', topicPath(TOPIC_ID))).toHaveLength(1))
    const [update] = api.requestsTo('PUT', topicPath(TOPIC_ID))
    expect(update.body).toEqual({
      name: 'Java',
      description: 'Ngôn ngữ và nền tảng Java.',
      active: true,
      pictureMediaId: image.id,
    })
  })

  it('save_ShouldDropThePictureAndKeepTheText_WhenTheServerSaysTheImageIsGone', async () => {
    const image = svgMedia()
    givenSignedInAdmin(new StubApiServer())
      .on('GET', TOPICS_PATH, jsonResponse(200, topicList(activeTopic({ pictureMediaId: image.id, picture: toMediaRef(image) }))))
      .on(
        'PUT',
        topicPath(TOPIC_ID),
        problemResponse(422, 'VALIDATION_FAILED', {
          errors: [{ field: 'pictureMediaId', code: 'MEDIA_NOT_FOUND', message: 'Image not found.' }],
        }),
      )
      .install()
    const user = userEvent.setup()
    renderAppRoute('/admin/topics')
    await user.click(await screen.findByRole('button', { name: 'Sửa Topic Java' }))
    await user.type(screen.getByLabelText('Tên'), ' Core')

    await user.click(screen.getByRole('button', { name: 'Lưu' }))

    expect(await screen.findByText(`Lỗi: ${MEDIA_MISSING_MESSAGE}`)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Chọn ảnh' })).toBeInTheDocument()
    expect(screen.getByLabelText('Tên')).toHaveValue('Java Core')
  })
})
