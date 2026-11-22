import { screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'

import { renderAppRoute } from '../app/testsupport/renderAppRoute'
import type { ReaderPageWidth } from '../shared/ui/ReaderPage'

describe('Reader page width', () => {
  it.each<[string, ReaderPageWidth]>([
    ['/', 'hub'],
    ['/topics', 'hub'],
    ['/series', 'hub'],
    ['/news', 'hub'],
    ['/search', 'hub'],
    ['/about', 'reading'],
    ['/articles?standalone=true', 'reading'],
    ['/articles/hieu-protobuf', 'reading'],
    ['/modules/thread-co-ban', 'reading'],
    ['/news/spring-boot-4-1', 'reading'],
    ['/series/java-concurrency', 'reading'],
    ['/topics/java', 'reading'],
    ['/khong-co-trang-nay', 'reading'],
  ])('render_ShouldDeclareWidth_WhenPageOpens (%s)', (path, width) => {
    vi.stubGlobal('fetch', () => new Promise<Response>(() => {}))

    renderAppRoute(path)

    expect(screen.getByRole('main').firstElementChild).toHaveClass(`reader-page-${width}`)
  })
})
