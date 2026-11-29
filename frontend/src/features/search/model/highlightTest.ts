import { describe, expect, it } from 'vitest'

import { highlightParts } from './highlight'

function hits(text: string, query: string): string[] {
  return highlightParts(text, query)
    .filter((part) => part.hit)
    .map((part) => part.text)
}

describe('highlightParts', () => {
  it('highlightParts_ShouldMarkMarkedWords_WhenQueryHasNoMarks', () => {
    expect(hits('Xử lý đồng thời trong Java', 'xu ly dong thoi')).toEqual(['Xử', 'lý', 'đồng', 'thời'])
  })

  it('highlightParts_ShouldKeepTheWholeText_WhenWordsAreMarked', () => {
    const text = '🚀 Java và JavaScript: đừng nhầm.'

    const parts = highlightParts(text, 'java')

    expect(parts.map((part) => part.text).join('')).toBe(text)
    expect(parts.filter((part) => part.hit).map((part) => part.text)).toEqual(['Java'])
  })

  it('highlightParts_ShouldMarkNothing_WhenQueryHasOnlyOneLetterWords', () => {
    expect(hits('a b c', 'a b')).toEqual([])
  })

  it('highlightParts_ShouldMarkWords_WhenTextIsDecomposed', () => {
    expect(hits('Đồng thời'.normalize('NFD'), 'đồng')).toEqual(['Đồng'])
  })
})
