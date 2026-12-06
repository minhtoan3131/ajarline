import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'

import { HttpClient } from '../../../shared/api/httpClient'
import { HttpClientProvider } from '../../../shared/api/HttpClientContext'
import { jsonResponse, problemResponse, StubApiServer } from '../../../shared/api/testsupport/StubApiServer'
import type { UploadResult } from '../api/adminMediaApi'
import {
  FIRST_MEDIA_PAGE_PATH,
  mediaPage,
  OTHER_MEDIA_ID,
  rasterMedia,
  svgMedia,
} from '../fixture/mediaAdminFixture'
import type { MediaUploadDialogProps } from './MediaUploadDialog'
import { MediaPicker } from './MediaPicker'

let nextUpload: UploadResult | null = null

vi.mock('./MediaUploadDialog', () => ({
  MediaUploadDialog: ({ onUploaded }: MediaUploadDialogProps) => (
    <button type="button" onClick={() => nextUpload !== null && onUploaded(nextUpload)}>
      Giả lập tải xong
    </button>
  ),
}))

function renderPicker(onSelect = vi.fn(), onClose = vi.fn()) {
  render(
    <HttpClientProvider client={new HttpClient()}>
      <MediaPicker onSelect={onSelect} onClose={onClose} />
    </HttpClientProvider>,
  )
  return { onSelect, onClose }
}

describe('MediaPicker', () => {
  it('select_ShouldReportTheChosenImageAndSendNoWrite_WhenAnImageIsClicked', async () => {
    const image = rasterMedia()
    const api = new StubApiServer().on('GET', FIRST_MEDIA_PAGE_PATH, jsonResponse(200, mediaPage(image, svgMedia()))).install()
    const { onSelect } = renderPicker()

    const user = userEvent.setup()
    await user.click(await screen.findByRole('button', { name: 'Chọn ảnh: Bàn làm việc có đèn' }))

    expect(onSelect).toHaveBeenCalledOnce()
    expect(onSelect).toHaveBeenCalledWith(image)
    expect(api.requests.every((request) => request.method === 'GET')).toBe(true)
  })

  it.each([
    ['201', true],
    ['200 (image already in the library)', false],
  ])('upload_ShouldChooseTheUploadedImage_When%s', async (_label, created) => {
    const uploaded = svgMedia({ id: OTHER_MEDIA_ID })
    nextUpload = { media: uploaded, created }
    new StubApiServer().on('GET', FIRST_MEDIA_PAGE_PATH, jsonResponse(200, mediaPage(rasterMedia()))).install()
    const { onSelect } = renderPicker()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Tải ảnh mới' }))
    await user.click(screen.getByRole('button', { name: 'Giả lập tải xong' }))

    expect(onSelect).toHaveBeenCalledWith(uploaded)
  })

  it('render_ShouldOfferUpload_WhenTheLibraryIsEmpty', async () => {
    new StubApiServer().on('GET', FIRST_MEDIA_PAGE_PATH, jsonResponse(200, mediaPage())).install()
    renderPicker()

    expect(await screen.findByText('Thư viện chưa có ảnh nào.')).toBeInTheDocument()
    // One button in the toolbar and one in the empty state.
    expect(screen.getAllByRole('button', { name: 'Tải ảnh mới' })).toHaveLength(2)
  })

  it('render_ShouldOfferRetry_WhenTheListFails', async () => {
    new StubApiServer()
      .on('GET', FIRST_MEDIA_PAGE_PATH, problemResponse(500, 'INTERNAL_ERROR'), jsonResponse(200, mediaPage(rasterMedia())))
      .install()
    renderPicker()
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Thử lại' }))

    expect(await screen.findByRole('button', { name: 'Chọn ảnh: Bàn làm việc có đèn' })).toBeInTheDocument()
  })
})
