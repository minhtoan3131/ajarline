import { describe, expect, it } from 'vitest'

import { articleSummary } from '../fixture/articleCollectionFixture'
import { groupByFirstLetter } from './letterGroups'

describe('groupByFirstLetter', () => {
  it('groupByFirstLetter_ShouldKeepServerOrderAndMarkLetterChanges_WhenLettersRepeat', () => {
    const titles = ['dùng record', 'Đọc stack trace', 'Docker nhiều tầng', 'Dữ liệu mẫu']

    const groups = groupByFirstLetter(titles.map((title) => articleSummary({ id: title, title })))

    expect(groups.map((group) => [group.letter, group.items.map((item) => item.title)])).toEqual([
      ['D', ['dùng record']],
      ['Đ', ['Đọc stack trace']],
      ['D', ['Docker nhiều tầng', 'Dữ liệu mẫu']],
    ])
  })

  it('groupByFirstLetter_ShouldReturnNoGroup_WhenListIsEmpty', () => {
    expect(groupByFirstLetter([])).toEqual([])
  })
})
