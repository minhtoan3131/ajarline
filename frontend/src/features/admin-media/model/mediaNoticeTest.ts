import { describe, expect, it } from 'vitest'

import { mediaNoticeFrom, mediaNoticeText } from './mediaNotice'

describe('mediaNoticeFrom', () => {
  it.each(['deleted', 'missing'])('mediaNoticeFrom_ShouldReadNotice_WhenKindIs%s', (kind) => {
    expect(mediaNoticeFrom({ notice: { kind } })).toEqual({ kind })
  })

  it.each([null, undefined, 'x', {}, { notice: null }, { notice: {} }, { notice: { kind: 'uploaded' } }])(
    'mediaNoticeFrom_ShouldGiveNull_WhenStateIsNotAKnownNotice(%j)',
    (state) => {
      expect(mediaNoticeFrom(state)).toBeNull()
    },
  )
})

describe('mediaNoticeText', () => {
  it('mediaNoticeText_ShouldGiveDifferentText_ForEveryKind', () => {
    const texts = [
      mediaNoticeText({ kind: 'uploaded' }),
      mediaNoticeText({ kind: 'duplicate', id: 'a' }),
      mediaNoticeText({ kind: 'deleted' }),
      mediaNoticeText({ kind: 'missing' }),
    ]

    expect(new Set(texts).size).toBe(4)
  })
})
