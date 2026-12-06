import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { describe, expect, it, vi } from 'vitest'

import { HttpClient } from '../../../shared/api/httpClient'
import { HttpClientProvider } from '../../../shared/api/HttpClientContext'
import { jsonResponse, StubApiServer } from '../../../shared/api/testsupport/StubApiServer'
import { rasterRef } from '../../../shared/media/mediaRefFixture'
import type { MediaRef } from '../../../shared/media/mediaRef'
import { FIRST_MEDIA_PAGE_PATH, mediaPage, rasterMedia } from '../fixture/mediaAdminFixture'
import { MediaPickerField } from './MediaPickerField'

/** The field inside a form, with the state a real form would hold. */
function Harness({ initial = null, onSubmit = () => {} }: { initial?: MediaRef | null; onSubmit?: () => void }) {
  const [value, setValue] = useState<MediaRef | null>(initial)
  return (
    <HttpClientProvider client={new HttpClient()}>
      <form
        onSubmit={(event) => {
          event.preventDefault()
          onSubmit()
        }}
      >
        <MediaPickerField label="Ảnh bìa" value={value} onChange={setValue} error={null} />
        <output aria-label="Giá trị">{value?.id ?? 'none'}</output>
      </form>
    </HttpClientProvider>
  )
}

describe('MediaPickerField', () => {
  it('render_ShouldOfferChoosing_WhenNoImageIsChosen', () => {
    render(<Harness />)

    expect(screen.getByText('Chưa chọn ảnh.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Chọn ảnh' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Bỏ ảnh' })).toBeNull()
  })

  it('render_ShouldShowPreviewAndWords_WhenAnImageIsChosen', () => {
    const { container } = render(<Harness initial={rasterRef()} />)

    expect(container.querySelector('img')).toHaveAttribute('src', rasterRef().url)
    expect(screen.getByText('4000 × 3000 · Lan Anh')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Đổi ảnh' })).toBeInTheDocument()
  })

  it('remove_ShouldEmptyTheField_WhenRemoveIsClicked', async () => {
    render(<Harness initial={rasterRef()} />)

    await userEvent.click(screen.getByRole('button', { name: 'Bỏ ảnh' }))

    expect(screen.getByLabelText('Giá trị')).toHaveTextContent('none')
    expect(screen.getByText('Chưa chọn ảnh.')).toBeInTheDocument()
  })

  it('choose_ShouldFillTheFieldWithAMediaRefOnly_WhenAnImageIsPicked', async () => {
    const image = rasterMedia()
    new StubApiServer().on('GET', FIRST_MEDIA_PAGE_PATH, jsonResponse(200, mediaPage(image))).install()
    render(<Harness />)
    const user = userEvent.setup()

    await user.click(screen.getByRole('button', { name: 'Chọn ảnh' }))
    await user.click(await screen.findByRole('button', { name: 'Chọn ảnh: Bàn làm việc có đèn' }))

    expect(screen.getByLabelText('Giá trị')).toHaveTextContent(image.id)
    expect(screen.queryByRole('dialog')).toBeNull()
  })

  it('search_ShouldNotSubmitTheFormAroundTheField_WhenTheSearchBoxIsSubmitted', async () => {
    new StubApiServer()
      .on('GET', FIRST_MEDIA_PAGE_PATH, jsonResponse(200, mediaPage(rasterMedia())))
      .on('GET', '/api/admin/v1/media?q=den&page=0&pageSize=24', jsonResponse(200, mediaPage(rasterMedia())))
      .install()
    const onSubmit = vi.fn()
    render(<Harness onSubmit={onSubmit} />)
    const user = userEvent.setup()
    await user.click(screen.getByRole('button', { name: 'Chọn ảnh' }))

    await user.type(await screen.findByLabelText('Tìm theo alt, credit hoặc ghi chú'), 'den{Enter}')

    expect(await screen.findByRole('button', { name: 'Chọn ảnh: Bàn làm việc có đèn' })).toBeInTheDocument()
    expect(onSubmit).not.toHaveBeenCalled()
  })

  it('render_ShouldShowTheErrorAndDescribeTheField_WhenErrorIsGiven', () => {
    render(
      <MediaPickerField
        label="Ảnh bìa"
        value={null}
        error="Ảnh này không còn trong thư viện."
        onChange={() => {}}
      />,
    )

    expect(screen.getByText('Lỗi: Ảnh này không còn trong thư viện.')).toBeInTheDocument()
    expect(screen.getByRole('group', { name: 'Ảnh bìa' })).toHaveAccessibleDescription(
      'Lỗi: Ảnh này không còn trong thư viện.',
    )
  })
})
