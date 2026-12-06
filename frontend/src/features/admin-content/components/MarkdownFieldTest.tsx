import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useState } from 'react'
import { afterEach, describe, expect, it, vi } from 'vitest'

import { HttpClient } from '../../../shared/api/httpClient'
import { HttpClientProvider } from '../../../shared/api/HttpClientContext'
import { jsonResponse, StubApiServer } from '../../../shared/api/testsupport/StubApiServer'
import { toMediaRef, type MediaRef } from '../../../shared/media/mediaRef'
import { FIRST_MEDIA_PAGE_PATH, mediaPage, rasterMedia } from '../../admin-media/fixture/mediaAdminFixture'
import { MarkdownField } from './MarkdownField'

const IMAGE = rasterMedia()
const SNIPPET = `![Bàn làm việc có đèn](media:${IMAGE.id})`
const PICK_BUTTON = 'Chọn ảnh: Bàn làm việc có đèn'

function Harness({
  initial = '',
  disabled = false,
  onImageInserted = () => {},
}: {
  initial?: string
  disabled?: boolean
  onImageInserted?: (media: MediaRef) => void
}) {
  const [value, setValue] = useState(initial)
  return (
    <HttpClientProvider client={new HttpClient()}>
      <form onSubmit={(event) => event.preventDefault()}>
        <MarkdownField
          id="body"
          label="Nội dung"
          value={value}
          error={null}
          onChange={setValue}
          rows={6}
          disabled={disabled}
          onImageInserted={onImageInserted}
        />
      </form>
    </HttpClientProvider>
  )
}

function givenLibrary() {
  new StubApiServer().on('GET', FIRST_MEDIA_PAGE_PATH, jsonResponse(200, mediaPage(IMAGE))).install()
}

afterEach(() => {
  Reflect.deleteProperty(document, 'execCommand')
})

describe('MarkdownField', () => {
  it('insert_ShouldPutTheImageParagraphInTheText_WhenAnImageIsPicked', async () => {
    givenLibrary()
    const onImageInserted = vi.fn()
    render(<Harness onImageInserted={onImageInserted} />)
    const user = userEvent.setup()

    await user.click(screen.getByRole('button', { name: 'Chèn ảnh' }))
    await user.click(await screen.findByRole('button', { name: PICK_BUTTON }))

    const field = screen.getByLabelText('Nội dung')
    expect(field).toHaveValue(`${SNIPPET}\n\n`)
    expect(field).toHaveFocus()
    expect(screen.queryByRole('dialog')).toBeNull()
    expect(onImageInserted).toHaveBeenCalledWith(toMediaRef(IMAGE))
  })

  it('insert_ShouldPutTheImageAtTheCaretAndMoveTheCaretAfterIt_WhenTextIsLonger', async () => {
    givenLibrary()
    render(<Harness initial="abcdef" />)
    const user = userEvent.setup()
    const field = screen.getByLabelText('Nội dung') as HTMLTextAreaElement
    field.setSelectionRange(3, 3)

    await user.click(screen.getByRole('button', { name: 'Chèn ảnh' }))
    await user.click(await screen.findByRole('button', { name: PICK_BUTTON }))

    expect(field).toHaveValue(`abc\n\n${SNIPPET}\n\ndef`)
    expect(field.selectionStart).toBe(3 + 2 + SNIPPET.length + 2)
    expect(field.selectionEnd).toBe(field.selectionStart)
  })

  it('insert_ShouldReplaceTheSelection_WhenTextIsSelected', async () => {
    givenLibrary()
    render(<Harness initial="abc XXX def" />)
    const user = userEvent.setup()
    const field = screen.getByLabelText('Nội dung') as HTMLTextAreaElement
    field.setSelectionRange(4, 7)

    await user.click(screen.getByRole('button', { name: 'Chèn ảnh' }))
    await user.click(await screen.findByRole('button', { name: PICK_BUTTON }))

    expect(field).toHaveValue(`abc \n\n${SNIPPET}\n\n def`)
  })

  it('insert_ShouldTypeTheTextIntoTheField_WhenTheBrowserCanDoIt', async () => {
    const execCommand = vi.fn(() => true)
    Object.defineProperty(document, 'execCommand', { value: execCommand, configurable: true })
    givenLibrary()
    render(<Harness />)
    const user = userEvent.setup()

    await user.click(screen.getByRole('button', { name: 'Chèn ảnh' }))
    await user.click(await screen.findByRole('button', { name: PICK_BUTTON }))

    expect(execCommand).toHaveBeenCalledWith('insertText', false, `${SNIPPET}\n\n`)
    // The browser makes the change. The component does not set the text a second time.
    expect(screen.getByLabelText('Nội dung')).toHaveValue('')
  })

  it('close_ShouldChangeNothingAndFocusTheField_WhenThePickerIsClosedWithoutAChoice', async () => {
    givenLibrary()
    const onImageInserted = vi.fn()
    render(<Harness initial="abc" onImageInserted={onImageInserted} />)
    const user = userEvent.setup()

    await user.click(screen.getByRole('button', { name: 'Chèn ảnh' }))
    await user.click(await screen.findByRole('button', { name: 'Đóng' }))

    const field = screen.getByLabelText('Nội dung')
    expect(field).toHaveValue('abc')
    expect(field).toHaveFocus()
    expect(onImageInserted).not.toHaveBeenCalled()
  })

  it('render_ShouldDisableTheButton_WhenTheFieldIsDisabled', () => {
    render(<Harness disabled />)

    expect(screen.getByRole('button', { name: 'Chèn ảnh' })).toBeDisabled()
  })
})
