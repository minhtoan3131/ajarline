import { describe, expect, it } from 'vitest'

import type { MediaPage } from '../types'
import {
  describeMediaEmpty,
  mediaListSearch,
  MAX_MEDIA_SEARCH_LENGTH,
  NO_MEDIA_FILTER,
  parseMediaListQuery,
  type MediaListQuery,
} from './mediaListState'

function emptyPage(): MediaPage {
  return { items: [], page: 0, pageSize: 24, totalItems: 0, totalPages: 0 }
}

describe('parseMediaListQuery', () => {
  it('parseMediaListQuery_ShouldUseDefaults_WhenUrlHasNoParams', () => {
    expect(parseMediaListQuery(new URLSearchParams(''))).toEqual(NO_MEDIA_FILTER)
  })

  it('parseMediaListQuery_ShouldKeepKnownLicensesOnceInOrder_WhenUrlRepeatsOrMixesThem', () => {
    const query = parseMediaListQuery(new URLSearchParams('licenses=CC0,OWN,OWN,XYZ,cc0'))

    expect(query.licenses).toEqual(['OWN', 'CC0'])
  })

  it('parseMediaListQuery_ShouldDropEveryLicense_WhenAllAreUnknown', () => {
    expect(parseMediaListQuery(new URLSearchParams('licenses=XYZ')).licenses).toEqual([])
  })

  it('parseMediaListQuery_ShouldTrimAndCutSearchText_WhenTextIsTooLong', () => {
    const params = new URLSearchParams({ q: `  ${'a'.repeat(400)}  ` })

    expect(parseMediaListQuery(params).q).toBe('a'.repeat(MAX_MEDIA_SEARCH_LENGTH))
  })

  it.each(['abc', '-1', '1.5', ''])('parseMediaListQuery_ShouldOpenFirstPage_WhenPageIs"%s"', (page) => {
    expect(parseMediaListQuery(new URLSearchParams({ page })).page).toBe(0)
  })

  it('parseMediaListQuery_ShouldReadPage_WhenPageIsANumber', () => {
    expect(parseMediaListQuery(new URLSearchParams('page=2')).page).toBe(2)
  })
})

describe('mediaListSearch', () => {
  it('mediaListSearch_ShouldGiveEmptyText_WhenQueryIsDefault', () => {
    expect(mediaListSearch(NO_MEDIA_FILTER)).toBe('')
  })

  it('mediaListSearch_ShouldWriteLicensesInOrderThenTextThenPage_WhenAllAreSet', () => {
    const query: MediaListQuery = { licenses: ['CC0', 'OWN'], q: 'làm', page: 2 }

    expect(mediaListSearch(query)).toBe('?licenses=OWN,CC0&q=l%C3%A0m&page=2')
  })

  it('mediaListSearch_ShouldGiveSameQuery_WhenTextIsParsedBack', () => {
    const query: MediaListQuery = { licenses: ['OWN', 'CC_BY_SA'], q: 'bàn làm việc', page: 3 }

    expect(parseMediaListQuery(new URLSearchParams(mediaListSearch(query)))).toEqual(query)
  })
})

describe('describeMediaEmpty', () => {
  it('describeMediaEmpty_ShouldGiveNull_WhenPageHasImages', () => {
    const page = { ...emptyPage(), items: [{} as MediaPage['items'][number]] }

    expect(describeMediaEmpty(NO_MEDIA_FILTER, page)).toBeNull()
  })

  it('describeMediaEmpty_ShouldSayLibraryEmpty_WhenNothingIsFiltered', () => {
    expect(describeMediaEmpty(NO_MEDIA_FILTER, emptyPage())).toBe('library-empty')
  })

  it('describeMediaEmpty_ShouldSayNoMatch_WhenFilterGivesNothing', () => {
    expect(describeMediaEmpty({ ...NO_MEDIA_FILTER, q: 'x' }, emptyPage())).toBe('no-match')
  })

  it('describeMediaEmpty_ShouldSayPastEnd_WhenPageIsAfterTheLast', () => {
    expect(describeMediaEmpty({ ...NO_MEDIA_FILTER, page: 4 }, emptyPage())).toBe('past-end')
  })
})
