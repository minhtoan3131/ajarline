import { render, screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'

import { ArticlePreview } from '../features/admin-content/components/ArticlePreview'
import { renderAppRoute } from '../app/testsupport/renderAppRoute'
import { jsonResponse, StubApiServer } from '../shared/api/testsupport/StubApiServer'
import { rasterRef } from '../shared/media/mediaRefFixture'

const PHOTO = rasterRef()
const MEDIA = { [PHOTO.id]: PHOTO }

const FIXTURE = [
  '## Tiêu đề phụ',
  '- một\n- hai',
  '```java\nclass A {}\n```',
  '| A | B |\n|---|---|\n| 1 | 2 |',
  '[Liên kết ngoài](https://example.com) và `mã`',
  `![Sơ đồ luồng](media:${PHOTO.id} "Hình 1. Luồng đăng nhập")`,
  '<script>alert(1)</script>',
].join('\n\n')

function rendererHtml(container: HTMLElement): string {
  return container.querySelector('.md-content')?.innerHTML ?? ''
}

describe('Rendering parity', () => {
  it('render_ShouldProduceSameMarkup_WhenPreviewAndPublicPageRenderSameMarkdown', async () => {
    // Given
    const preview = render(
      <ArticlePreview
        fields={{ title: 'T', slug: 't', summary: 'S', bodyMarkdown: FIXTURE, topicIds: [], placement: null }}
        media={MEDIA}
      />,
    )
    const previewHtml = rendererHtml(preview.container)
    preview.unmount()

    // When
    new StubApiServer()
      .on(
        'GET',
        '/api/v1/articles/t',
        jsonResponse(200, {
          id: 'a',
          type: 'article',
          slug: 't',
          title: 'T',
          summary: 'S',
          bodyMarkdown: FIXTURE,
          media: MEDIA,
          topics: [],
          series: null,
          module: null,
          previousArticle: null,
          nextArticle: null,
          publishedAt: '2026-11-01T02:00:00Z',
          updatedAt: '2026-11-01T02:00:00Z',
        }),
      )
      .install()
    renderAppRoute('/articles/t')
    const publicArticle = await screen.findByRole('article')

    // Then
    expect(previewHtml).not.toBe('')
    expect(rendererHtml(publicArticle)).toBe(previewHtml)
  })
})
