import { describe, expect, it } from 'vitest'

import { contentItem } from '../../topic-browsing/fixture/publicTopicFixture'
import { searchResponse } from '../fixture/searchFixture'
import { viewOf, withMorePage } from './searchState'

describe('viewOf', () => {
  it('viewOf_ShouldReturnResults_WhenTheAnswerHasItems', () => {
    expect(viewOf(searchResponse([contentItem()]), false)).toEqual({ kind: 'results' })
  })

  it('viewOf_ShouldReturnResults_WhenTheAnswerHasItemsAndIsDegraded', () => {
    expect(viewOf(searchResponse([contentItem()], { degraded: true }), false)).toEqual({ kind: 'results' })
  })

  it('viewOf_ShouldReturnNoResultNotFiltered_WhenNothingMatchesAndNoFilterIsSet', () => {
    expect(viewOf(searchResponse([]), false)).toEqual({ kind: 'noResult', filtered: false })
  })

  it('viewOf_ShouldReturnNoResultFiltered_WhenNothingMatchesAndAFilterIsSet', () => {
    expect(viewOf(searchResponse([]), true)).toEqual({ kind: 'noResult', filtered: true })
  })

  it('viewOf_ShouldReturnNoResult_WhenNothingMatchesAndTheAnswerIsDegraded', () => {
    expect(viewOf(searchResponse([], { degraded: true }), false)).toEqual({ kind: 'noResult', filtered: false })
  })

  it('viewOf_ShouldReturnPastEnd_WhenThePageIsEmptyButSomethingWasRelevant', () => {
    expect(viewOf(searchResponse([], { noRelevantResult: false }), false)).toEqual({ kind: 'pastEnd' })
    expect(viewOf(searchResponse([], { noRelevantResult: false, degraded: true }), true)).toEqual({
      kind: 'pastEnd',
    })
  })
})

describe('withMorePage', () => {
  it('withMorePage_ShouldAppendTheNewItemsAtTheEnd_WhenTheNextPageHasItems', () => {
    const first = contentItem({ id: 'a' })
    const second = contentItem({ id: 'b' })

    const result = withMorePage([first], searchResponse([second], { hasMore: true }))

    expect(result.items.map((item) => item.id)).toEqual(['a', 'b'])
    expect(result.hasMore).toBe(true)
  })

  it('withMorePage_ShouldKeepTheListAndStopAsking_WhenTheNextPageIsEmpty', () => {
    const first = contentItem({ id: 'a' })

    const result = withMorePage([first], searchResponse([], { noRelevantResult: false, hasMore: true }))

    expect(result.items.map((item) => item.id)).toEqual(['a'])
    expect(result.hasMore).toBe(false)
  })

  it('withMorePage_ShouldKeepEveryItem_WhenTheSameItemComesAgain', () => {
    const item = contentItem({ id: 'a' })

    const result = withMorePage([item], searchResponse([item]))

    expect(result.items).toHaveLength(2)
  })
})
