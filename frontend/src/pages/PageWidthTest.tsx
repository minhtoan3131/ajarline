import { screen } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'

import { renderAppRoute } from '../app/testsupport/renderAppRoute'
import type { ReaderPageWidth } from '../shared/ui/ReaderPage'

describe('Reader page width', () => {
  it.each<[string, ReaderPageWidth]>([
    ['/', 'full'],
    ['/topics', 'full'],
    ['/series', 'full'],
    ['/news', 'full'],
    ['/search', 'full'],
    ['/about', 'reading'],
    ['/articles?standalone=true', 'hub'],
    ['/articles/hieu-protobuf', 'article'],
    ['/modules/thread-co-ban', 'reading'],
    ['/news/spring-boot-4-1', 'article'],
    ['/series/java-concurrency', 'hub'],
    ['/topics/java', 'hub'],
    ['/khong-co-trang-nay', 'reading'],
  ])('render_ShouldDeclareWidth_WhenPageOpens (%s)', (path, width) => {
    vi.stubGlobal('fetch', () => new Promise<Response>(() => {}))

    renderAppRoute(path)

    expect(screen.getByRole('main').firstElementChild).toHaveClass(`reader-page-${width}`)
  })
})
