import { fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useRef, useState } from 'react'
import { describe, expect, it, vi } from 'vitest'

import { AdminDialog, type AdminDialogProps } from './AdminDialog'

/** A button that opens the dialog, so tests can check focus going back to it. */
function Harness(props: Partial<Omit<AdminDialogProps, 'children'>>) {
  const [open, setOpen] = useState(false)
  return (
    <>
      <button type="button" onClick={() => setOpen(true)}>
        Mở
      </button>
      {open && (
        <AdminDialog title="Hộp thoại" onClose={() => setOpen(false)} {...props}>
          <input aria-label="Ô nhập" />
        </AdminDialog>
      )}
    </>
  )
}

function WithInitialFocus() {
  const inputRef = useRef<HTMLInputElement>(null)
  return (
    <AdminDialog title="Hộp thoại" onClose={() => {}} initialFocus={inputRef}>
      <input ref={inputRef} aria-label="Ô nhập" />
    </AdminDialog>
  )
}

describe('AdminDialog', () => {
  it('render_ShouldNameDialogByTitleAndLockScroll_WhenOpened', async () => {
    const user = userEvent.setup()
    render(<Harness />)

    await user.click(screen.getByRole('button', { name: 'Mở' }))

    expect(screen.getByRole('dialog', { name: 'Hộp thoại' })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Đóng' })).toHaveFocus()
    expect(document.body).toHaveClass('scroll-locked')
  })

  it('render_ShouldPutTokenClassOnPortalRoot_WhenOpened', async () => {
    const user = userEvent.setup()
    render(<Harness />)

    await user.click(screen.getByRole('button', { name: 'Mở' }))

    const root = screen.getByRole('dialog').parentElement
    expect(root).toHaveClass('admin-layer')
    expect(root?.parentElement).toBe(document.body)
  })

  it('render_ShouldUseAlertDialogRole_WhenRoleIsAlertDialog', () => {
    render(
      <AdminDialog title="Gỡ xuất bản?" role="alertdialog" onClose={() => {}}>
        <p>Nội dung</p>
      </AdminDialog>,
    )

    expect(screen.getByRole('alertdialog', { name: 'Gỡ xuất bản?' })).toBeInTheDocument()
  })

  it('render_ShouldFocusGivenElement_WhenInitialFocusIsSet', () => {
    render(<WithInitialFocus />)

    expect(screen.getByRole('textbox', { name: 'Ô nhập' })).toHaveFocus()
  })

  it('keyDown_ShouldCallOnClose_WhenEscapeIsPressed', async () => {
    const onClose = vi.fn()
    const user = userEvent.setup()
    render(
      <AdminDialog title="Hộp thoại" onClose={onClose}>
        <p>Nội dung</p>
      </AdminDialog>,
    )

    await user.keyboard('{Escape}')

    expect(onClose).toHaveBeenCalledTimes(1)
  })

  it('keyDown_ShouldNotCallOnClose_WhenCloseIsDisabled', async () => {
    const onClose = vi.fn()
    const user = userEvent.setup()
    render(
      <AdminDialog title="Hộp thoại" onClose={onClose} closeDisabled>
        <p>Nội dung</p>
      </AdminDialog>,
    )

    await user.keyboard('{Escape}')

    expect(onClose).not.toHaveBeenCalled()
    expect(screen.getByRole('button', { name: 'Đóng' })).toBeDisabled()
    expect(screen.getByRole('dialog')).toHaveFocus()
  })

  it('mouseDown_ShouldNotClose_WhenBackdropIsPressedByDefault', () => {
    const onClose = vi.fn()
    render(
      <AdminDialog title="Hộp thoại" onClose={onClose}>
        <p>Nội dung</p>
      </AdminDialog>,
    )

    fireEvent.mouseDown(screen.getByRole('dialog').parentElement as HTMLElement)

    expect(onClose).not.toHaveBeenCalled()
  })

  it('mouseDown_ShouldCloseOnlyOnBackdrop_WhenCloseOnBackdropIsOn', () => {
    const onClose = vi.fn()
    render(
      <AdminDialog title="Hộp thoại" onClose={onClose} closeOnBackdrop>
        <p>Nội dung</p>
      </AdminDialog>,
    )
    const dialog = screen.getByRole('dialog')

    fireEvent.mouseDown(dialog)
    expect(onClose).not.toHaveBeenCalled()

    fireEvent.mouseDown(dialog.parentElement as HTMLElement)
    expect(onClose).toHaveBeenCalledTimes(1)
  })

  it('close_ShouldReturnFocusAndUnlockScroll_WhenDialogCloses', async () => {
    const user = userEvent.setup()
    render(<Harness />)
    const opener = screen.getByRole('button', { name: 'Mở' })
    await user.click(opener)

    await user.keyboard('{Escape}')

    expect(screen.queryByRole('dialog')).toBeNull()
    expect(opener).toHaveFocus()
    expect(document.body).not.toHaveClass('scroll-locked')
  })
})
