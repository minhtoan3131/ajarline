import { describe, expect, it } from 'vitest'

import { articleOutlineOf } from './articleOutline'

function contentOf(html: string): HTMLElement {
  const container = document.createElement('div')
  container.innerHTML = html
  return container
}

describe('articleOutlineOf', () => {
  it('articleOutlineOf_ShouldListH2AndH3InPageOrder_WhenHeadingsHaveRendererIds', () => {
    const container = contentOf(
      '<h2 id="h-mot">Một</h2><p>x</p><h3 id="h-hai">Hai</h3><h2 id="h-ba">Ba</h2>',
    )

    expect(articleOutlineOf(container)).toEqual([
      { id: 'h-mot', text: 'Một', level: 2 },
      { id: 'h-hai', text: 'Hai', level: 3 },
      { id: 'h-ba', text: 'Ba', level: 2 },
    ])
  })

  it('articleOutlineOf_ShouldSkipHeadingsWithoutRendererPrefix_WhenIdIsOtherOrMissing', () => {
    const container = contentOf(
      '<h2 id="footnote-label">Chú thích</h2><h2>Không id</h2><h2 id="h-mot">Một</h2>',
    )

    expect(articleOutlineOf(container).map((item) => item.id)).toEqual(['h-mot'])
  })

  it('articleOutlineOf_ShouldSkipOtherLevels_WhenContentHasH1AndH4', () => {
    const container = contentOf('<h1 id="h-a">A</h1><h4 id="h-b">B</h4>')

    expect(articleOutlineOf(container)).toEqual([])
  })

  it('articleOutlineOf_ShouldReadWholeTextAndTrimIt_WhenHeadingHasInlineElements', () => {
    const container = contentOf('<h2 id="h-lock"> Dùng <code>lock</code> </h2>')

    expect(articleOutlineOf(container)[0]?.text).toBe('Dùng lock')
  })

  it('articleOutlineOf_ShouldKeepBothItems_WhenTwoHeadingsHaveTheSameText', () => {
    const container = contentOf('<h2 id="h-mo-dau">Mở đầu</h2><h2 id="h-mo-dau-2">Mở đầu</h2>')

    expect(articleOutlineOf(container).map((item) => item.id)).toEqual(['h-mo-dau', 'h-mo-dau-2'])
  })

  it('articleOutlineOf_ShouldReturnEmptyList_WhenContentHasNoHeading', () => {
    expect(articleOutlineOf(contentOf('<p>Chỉ có đoạn văn.</p>'))).toEqual([])
  })
})
