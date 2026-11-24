import { describe, expect, it } from 'vitest'

import { TOPIC_SWATCH_COUNT, topicSwatchOf } from './topicSwatch'

describe('topicSwatchOf', () => {
  it('topicSwatchOf_ShouldGiveSameSwatch_WhenSlugIsSame', () => {
    expect(topicSwatchOf('java')).toBe(topicSwatchOf('java'))
  })

  it.each(['java', 'spring-boot', 'postgresql', 'tri-tue-nhan-tao', '', 'a'])(
    'topicSwatchOf_ShouldStayInRange_WhenSlugIsAnyText (%j)',
    (slug) => {
      const swatch = topicSwatchOf(slug)
      expect(swatch).toBeGreaterThanOrEqual(1)
      expect(swatch).toBeLessThanOrEqual(TOPIC_SWATCH_COUNT)
    },
  )
})
