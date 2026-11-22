import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'

import { ReaderDates } from './ReaderDates'

describe('ReaderDates', () => {
  it('render_ShouldShowOnlyPublishDate_WhenBothInstantsAreTheSameVietnamDay', () => {
    // 02:00Z and 09:00Z are 09:00 and 16:00 on the same day in Vietnam.
    render(<ReaderDates publishedAt="2026-11-01T02:00:00Z" updatedAt="2026-11-01T09:00:00Z" />)

    expect(screen.getByText(/^Xuất bản/)).toHaveTextContent(/Xuất bản\s+1 tháng 11/)
    expect(screen.queryByText(/Cập nhật/)).toBeNull()
  })

  it('render_ShouldShowUpdateDate_WhenUpdateIsOnAnotherDay', () => {
    render(<ReaderDates publishedAt="2026-11-01T02:00:00Z" updatedAt="2026-11-03T02:00:00Z" />)

    expect(screen.getByText(/^Xuất bản/)).toHaveTextContent(/Cập nhật\s+3 tháng 11/)
  })

  it('render_ShouldShowUpdateDate_WhenInstantsShareUtcDayButNotVietnamDay', () => {
    // 16:59:59Z is still 5 October in Vietnam. 17:00:00Z is already 6 October.
    render(<ReaderDates publishedAt="2026-10-05T16:59:59Z" updatedAt="2026-10-05T17:00:00Z" />)

    expect(screen.getByText(/^Xuất bản/)).toHaveTextContent(/Cập nhật\s+6 tháng 10/)
  })
})
