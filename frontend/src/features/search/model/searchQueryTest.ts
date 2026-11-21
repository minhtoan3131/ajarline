import { describe, expect, it } from 'vitest'

import { parseSearchQuery, searchParamsOf, selectedTypesOf, typeLabelOf, typesParamOf } from './searchQuery'

describe('parseSearchQuery', () => {
  it('parseSearchQuery_ShouldTrimTheQuery_WhenItHasSpaces', () => {
    expect(parseSearchQuery(new URLSearchParams('q=%20%20java%20'))).toEqual({ q: 'java', typesParam: null })
  })

  it('parseSearchQuery_ShouldReturnEmptyQuery_WhenQIsMissing', () => {
    expect(parseSearchQuery(new URLSearchParams(''))).toEqual({ q: '', typesParam: null })
  })

  it('parseSearchQuery_ShouldKeepTypesAsWritten_WhenATokenIsUnknown', () => {
    expect(parseSearchQuery(new URLSearchParams('q=java&types=abc,article'))).toEqual({
      q: 'java',
      typesParam: 'abc,article',
    })
  })

  it('parseSearchQuery_ShouldIgnoreTypes_WhenTypesIsBlank', () => {
    expect(parseSearchQuery(new URLSearchParams('q=java&types=%20'))).toEqual({ q: 'java', typesParam: null })
  })
})

describe('searchParamsOf', () => {
  it('searchParamsOf_ShouldLeaveOutEmptyParts_WhenQueryHasNoTextAndNoTypes', () => {
    expect(searchParamsOf({ q: '', typesParam: null }).toString()).toBe('')
  })

  it('searchParamsOf_ShouldWriteBothParts_WhenQueryHasTextAndTypes', () => {
    expect(searchParamsOf({ q: 'java spring', typesParam: 'article,module' }).toString()).toBe(
      'q=java+spring&types=article%2Cmodule',
    )
  })
})

describe('selectedTypesOf and typesParamOf', () => {
  it('selectedTypesOf_ShouldReturnOnlyValidTokensInFixedOrder_WhenTypesIsMixed', () => {
    expect(selectedTypesOf('news,abc,article')).toEqual(['article', 'news'])
  })

  it('selectedTypesOf_ShouldReturnNothing_WhenTypesIsNull', () => {
    expect(selectedTypesOf(null)).toEqual([])
  })

  it('typesParamOf_ShouldJoinInFixedOrder_WhenSeveralTypesAreSelected', () => {
    expect(typesParamOf(['news', 'article'])).toBe('article,news')
  })

  it('typesParamOf_ShouldReturnNull_WhenNothingIsSelected', () => {
    expect(typesParamOf([])).toBeNull()
  })
})

describe('typeLabelOf', () => {
  it('typeLabelOf_ShouldNameNewsAsSelectedNews_WhenTypeIsNews', () => {
    expect(typeLabelOf('news')).toBe('Tin chọn lọc')
  })
})
