import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'

import { AdminStateBlock } from './AdminStateBlock'

describe('AdminStateBlock', () => {
  it('render_ShouldUseStatusRole_WhenKindIsLoading', () => {
    render(<AdminStateBlock kind="loading" text="Đang tải…" />)

    expect(screen.getByRole('status')).toHaveTextContent('Đang tải…')
  })

  it('render_ShouldUseAlertRoleAndRetryButton_WhenKindIsErrorWithRetry', async () => {
    const onRetry = vi.fn()
    const user = userEvent.setup()
    render(<AdminStateBlock kind="error" text="Không tải được." onRetry={onRetry} />)

    expect(screen.getByRole('alert')).toHaveTextContent('Không tải được.')
    await user.click(screen.getByRole('button', { name: 'Thử lại' }))

    expect(onRetry).toHaveBeenCalledTimes(1)
  })

  it('render_ShouldShowNoRetryButton_WhenKindIsErrorWithoutRetry', () => {
    render(<AdminStateBlock kind="error" text="Không tìm thấy." />)

    expect(screen.getByRole('alert')).toHaveTextContent('Không tìm thấy.')
    expect(screen.queryByRole('button', { name: 'Thử lại' })).toBeNull()
  })

  it('render_ShouldHaveNoRoleAndShowActions_WhenKindIsEmpty', () => {
    render(
      <AdminStateBlock kind="empty" text="Chưa có nội dung nào.">
        <button type="button">Bỏ lọc</button>
      </AdminStateBlock>,
    )

    expect(screen.queryByRole('status')).toBeNull()
    expect(screen.queryByRole('alert')).toBeNull()
    expect(screen.getByText('Chưa có nội dung nào.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Bỏ lọc' })).toBeInTheDocument()
  })
})
