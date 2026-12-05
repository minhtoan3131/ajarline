import { describe, expect, it } from 'vitest'

import { NO_MEDIA_FILTER } from './model/mediaListState'
import { mediaDetailPath, mediaLibraryPath } from './mediaRoutes'

describe('mediaRoutes', () => {
  it('mediaLibraryPath_ShouldGiveBasePath_WhenQueryIsDefault', () => {
    expect(mediaLibraryPath(NO_MEDIA_FILTER)).toBe('/admin/media')
  })

  it('mediaLibraryPath_ShouldAppendSearch_WhenQueryHasFilters', () => {
    expect(mediaLibraryPath({ licenses: ['OWN'], q: '', page: 1 })).toBe('/admin/media?licenses=OWN&page=1')
  })

  it('mediaDetailPath_ShouldPutIdAfterLibraryPath', () => {
    expect(mediaDetailPath('abc')).toBe('/admin/media/abc')
  })
})
