import { describe, expect, it } from 'vitest'

import { sameMedia, toMediaRef } from './mediaRef'
import { rasterRef, svgRef } from './mediaRefFixture'

describe('toMediaRef', () => {
  it('toMediaRef_ShouldKeepOnlyTheFieldsOfAMediaRef_WhenTheImageHasMore', () => {
    const adminImage = { ...rasterRef(), license: 'CC_BY', usages: [] }

    expect(toMediaRef(adminImage)).toEqual(rasterRef())
  })
})

describe('sameMedia', () => {
  it('sameMedia_ShouldBeTrue_WhenBothPointAtTheSameImage', () => {
    expect(sameMedia(rasterRef(), rasterRef({ url: '/media/other.webp' }))).toBe(true)
  })

  it('sameMedia_ShouldBeTrue_WhenBothAreNone', () => {
    expect(sameMedia(null, null)).toBe(true)
  })

  it('sameMedia_ShouldBeFalse_WhenImagesDiffer', () => {
    expect(sameMedia(rasterRef(), svgRef())).toBe(false)
  })

  it('sameMedia_ShouldBeFalse_WhenOnlyOneSideHasAnImage', () => {
    expect(sameMedia(rasterRef(), null)).toBe(false)
    expect(sameMedia(null, rasterRef())).toBe(false)
  })
})
