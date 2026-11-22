import { describe, expect, it } from 'vitest'

import { headingSlug } from './headingId'

describe('headingSlug', () => {
  it.each([
    ['Giới thiệu', 'h-gioi-thieu'],
    ['Đường đi ngắn nhất', 'h-duong-di-ngan-nhat'],
    ['Mở đầu', 'h-mo-dau'],
    ['Java 25', 'h-java-25'],
  ])('headingSlug_ShouldRemoveAccents_WhenTextIsVietnamese (%s)', (text, expected) => {
    expect(headingSlug(text)).toBe(expected)
  })

  it('headingSlug_ShouldJoinWordsWithOneDash_WhenTextHasSymbols', () => {
    expect(headingSlug('Dùng `synchronized` & lock!')).toBe('h-dung-synchronized-lock')
  })

  it('headingSlug_ShouldTrimDashes_WhenTextStartsAndEndsWithSymbols', () => {
    expect(headingSlug('--- Kết luận ---')).toBe('h-ket-luan')
  })

  it.each([[''], ['   '], ['🚀'], ['---']])(
    'headingSlug_ShouldUseFallback_WhenTextHasNoLetterOrDigit (%j)',
    (text) => {
      expect(headingSlug(text)).toBe('h-muc')
    },
  )

  it('headingSlug_ShouldGiveSameResult_WhenCalledTwice', () => {
    expect(headingSlug('Giới thiệu')).toBe(headingSlug('Giới thiệu'))
  })
})
