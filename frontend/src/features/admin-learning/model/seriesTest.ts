import { describe, expect, it } from 'vitest'

import { rasterRef } from '../../../shared/media/mediaRefFixture'
import { draftSeries } from '../fixture/learningAdminFixture'
import { seriesFieldsOf, toSeriesEditable } from './series'

describe('series model', () => {
  it('toSeriesEditable_ShouldEqualSavedValues_WhenFormIsUnchanged', () => {
    const cover = rasterRef()
    const series = draftSeries({ coverMediaId: cover.id, cover, topicIds: ['topic-a'] })

    expect(toSeriesEditable(seriesFieldsOf(series))).toEqual({
      title: series.title,
      slug: series.slug,
      summary: series.summary,
      overviewMarkdown: series.overviewMarkdown,
      topicIds: ['topic-a'],
      coverMediaId: cover.id,
    })
  })

  it('toSeriesEditable_ShouldSendNullCover_WhenThereIsNoCover', () => {
    expect(toSeriesEditable(seriesFieldsOf(draftSeries())).coverMediaId).toBeNull()
  })

  it('seriesFieldsOf_ShouldKeepTheCoverForThePreview_WhenSeriesHasACover', () => {
    const cover = rasterRef()

    expect(seriesFieldsOf(draftSeries({ coverMediaId: cover.id, cover })).cover).toEqual(cover)
  })
})
