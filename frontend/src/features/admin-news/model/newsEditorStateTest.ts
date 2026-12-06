import { describe, expect, it } from 'vitest'

import { draftNews, publicationOfNews } from '../fixture/newsAdminFixture'
import { rasterRef, svgRef } from '../../../shared/media/mediaRefFixture'
import { createNewsEditorState, isDirty, newsEditorReducer } from './newsEditorState'

const LOADED = { value: draftNews(), etag: '"1"' }

describe('newsEditorReducer', () => {
  it('reduce_ShouldReplaceEtag_WhenNewsIsSaved', () => {
    let state = createNewsEditorState({ initial: LOADED, initialNotice: null })
    state = newsEditorReducer(state, { type: 'field-changed', field: 'slug', value: 'Spring-Boot' })
    state = newsEditorReducer(state, { type: 'mutation-started', pending: 'saving', submitted: state.fields })

    state = newsEditorReducer(state, {
      type: 'news-saved',
      news: { value: draftNews({ revision: 2, slug: 'spring-boot' }), etag: '"2"' },
      notice: 'saved',
    })

    expect(state.current?.etag).toBe('"2"')
    expect(state.fields.slug).toBe('spring-boot')
    expect(isDirty(state)).toBe(false)
  })

  it('reduce_ShouldKeepTypedText_WhenFieldChangesDuringSave', () => {
    let state = createNewsEditorState({ initial: LOADED, initialNotice: null })
    state = newsEditorReducer(state, { type: 'mutation-started', pending: 'saving', submitted: state.fields })
    state = newsEditorReducer(state, { type: 'field-changed', field: 'title', value: 'Gõ trong lúc lưu' })

    state = newsEditorReducer(state, {
      type: 'news-saved',
      news: { value: draftNews({ revision: 2 }), etag: '"2"' },
      notice: 'saved',
    })

    expect(state.fields.title).toBe('Gõ trong lúc lưu')
    expect(isDirty(state)).toBe(true)
  })

  it('reduce_ShouldMarkFormDirty_WhenSourceChanges', () => {
    const state = createNewsEditorState({ initial: LOADED, initialNotice: null })

    const changed = newsEditorReducer(state, { type: 'field-changed', field: 'sourceUrl', value: 'https://other.example' })

    expect(isDirty(changed)).toBe(true)
  })

  it('reduce_ShouldMarkFormDirty_WhenTopicSelectionChanges', () => {
    const state = createNewsEditorState({ initial: LOADED, initialNotice: null })

    const changed = newsEditorReducer(state, { type: 'topics-changed', topicIds: ['topic-a'] })

    expect(isDirty(changed)).toBe(true)
  })

  it('reduce_ShouldClearOnlyThatFieldError_WhenFieldWithErrorIsEdited', () => {
    let state = createNewsEditorState({ initial: LOADED, initialNotice: null })
    state = newsEditorReducer(state, {
      type: 'mutation-failed',
      failure: { kind: 'field', field: 'slug', message: 'Slug này đã được một tin khác sử dụng.' },
    })

    const afterTitle = newsEditorReducer(state, { type: 'field-changed', field: 'title', value: 'x' })
    const afterSlug = newsEditorReducer(state, { type: 'field-changed', field: 'slug', value: 'x' })

    expect(afterTitle.failure).not.toBeNull()
    expect(afterSlug.failure).toBeNull()
  })

  it.each(['sourceName', 'sourceUrl', 'sourcePublishedAt'] as const)(
    'reduce_ShouldClearSourceError_WhenSourceField%sIsEdited',
    (field) => {
      let state = createNewsEditorState({ initial: LOADED, initialNotice: null })
      state = newsEditorReducer(state, {
        type: 'mutation-failed',
        failure: { kind: 'field', field: 'source', message: 'Chưa đủ nguồn để xuất bản.' },
      })

      const edited = newsEditorReducer(state, { type: 'field-changed', field, value: 'x' })

      expect(edited.failure).toBeNull()
    },
  )

  it('reduce_ShouldKeepSourceError_WhenTitleIsEdited', () => {
    let state = createNewsEditorState({ initial: LOADED, initialNotice: null })
    state = newsEditorReducer(state, {
      type: 'mutation-failed',
      failure: { kind: 'field', field: 'source', message: 'Chưa đủ nguồn để xuất bản.' },
    })

    const edited = newsEditorReducer(state, { type: 'field-changed', field: 'title', value: 'x' })

    expect(edited.failure).not.toBeNull()
  })

  it('reduce_ShouldReplaceEtagAndStatus_WhenPublicationChanges', () => {
    const state = createNewsEditorState({ initial: LOADED, initialNotice: null })

    const published = newsEditorReducer(state, {
      type: 'publication-changed',
      publication: {
        value: publicationOfNews(draftNews(), { status: 'PUBLISHED', revision: 2, publishedAt: '2026-11-19T03:00:00Z' }),
        etag: '"2"',
      },
      notice: 'published',
    })

    expect(published.current?.etag).toBe('"2"')
    expect(published.current?.value).toMatchObject({ status: 'PUBLISHED', revision: 2, publishedAt: '2026-11-19T03:00:00Z' })
    expect(published.notice).toBe('published')
  })

  it('reduce_ShouldKeepForm_WhenPublicationChanges', () => {
    const state = createNewsEditorState({ initial: LOADED, initialNotice: null })

    const published = newsEditorReducer(state, {
      type: 'publication-changed',
      publication: { value: publicationOfNews(draftNews(), { status: 'PUBLISHED', revision: 2 }), etag: '"2"' },
      notice: 'published',
    })

    expect(published.fields).toEqual(state.fields)
    expect(published.current?.value.title).toBe(draftNews().title)
    expect(isDirty(published)).toBe(false)
  })

  it('reduce_ShouldDropLocalChanges_WhenNewsIsReloaded', () => {
    let state = createNewsEditorState({ initial: LOADED, initialNotice: null })
    state = newsEditorReducer(state, { type: 'field-changed', field: 'title', value: 'Bản của tôi' })

    state = newsEditorReducer(state, {
      type: 'news-reloaded',
      news: { value: draftNews({ revision: 2, title: 'Bản từ nơi khác' }), etag: '"2"' },
    })

    expect(state.fields.title).toBe('Bản từ nơi khác')
    expect(state.current?.etag).toBe('"2"')
    expect(isDirty(state)).toBe(false)
  })
})

describe('newsEditorReducer cover', () => {
  it('reduce_ShouldMakeTheFormDirtyAndClearTheCoverError_WhenACoverIsChosen', () => {
    let state = createNewsEditorState({ initial: LOADED, initialNotice: null })
    state = newsEditorReducer(state, {
      type: 'mutation-failed',
      failure: { kind: 'field', field: 'cover', message: 'x' },
    })

    state = newsEditorReducer(state, { type: 'cover-changed', cover: rasterRef() })

    expect(state.fields.cover).toEqual(rasterRef())
    expect(isDirty(state)).toBe(true)
    expect(state.failure).toBeNull()
  })

  it('reduce_ShouldDropTheCoverAndKeepTheText_WhenTheServerSaysTheImageIsGone', () => {
    let state = createNewsEditorState({ initial: LOADED, initialNotice: null })
    state = newsEditorReducer(state, { type: 'field-changed', field: 'title', value: 'Tiêu đề mới' })
    state = newsEditorReducer(state, { type: 'cover-changed', cover: rasterRef() })

    state = newsEditorReducer(state, {
      type: 'mutation-failed',
      failure: { kind: 'field', field: 'cover', message: 'x' },
    })

    expect(state.fields.cover).toBeNull()
    expect(state.fields.title).toBe('Tiêu đề mới')
  })

  it('reduce_ShouldKeepTheCover_WhenAnotherFailureHappens', () => {
    let state = createNewsEditorState({ initial: LOADED, initialNotice: null })
    state = newsEditorReducer(state, { type: 'cover-changed', cover: rasterRef() })

    state = newsEditorReducer(state, {
      type: 'mutation-failed',
      failure: { kind: 'field', field: 'slug', message: 'x' },
    })

    expect(state.fields.cover).toEqual(rasterRef())
  })
})

describe('newsEditorReducer images', () => {
  const PHOTO = rasterRef()
  const DRAWING = svgRef()

  it('createNewsEditorState_ShouldTakeTheImagesOfTheNews_WhenNewsIsLoaded', () => {
    const initial = { value: draftNews({ media: { [PHOTO.id]: PHOTO } }), etag: '"1"' }

    expect(createNewsEditorState({ initial, initialNotice: null }).media).toEqual({ [PHOTO.id]: PHOTO })
  })

  it('reduce_ShouldAddTheImageWithoutMakingTheFormDirty_WhenAnImageIsInserted', () => {
    const state = newsEditorReducer(createNewsEditorState({ initial: LOADED, initialNotice: null }), {
      type: 'image-inserted',
      media: PHOTO,
    })

    expect(state.media[PHOTO.id]).toEqual(PHOTO)
    expect(isDirty(state)).toBe(false)
  })

  it('reduce_ShouldReplaceTheImages_WhenNewsIsReloaded', () => {
    let state = createNewsEditorState({ initial: LOADED, initialNotice: null })
    state = newsEditorReducer(state, { type: 'image-inserted', media: PHOTO })

    state = newsEditorReducer(state, {
      type: 'news-reloaded',
      news: { value: draftNews({ revision: 2, media: { [DRAWING.id]: DRAWING } }), etag: '"2"' },
    })

    expect(state.media).toEqual({ [DRAWING.id]: DRAWING })
  })

  it('reduce_ShouldKeepTheNewImage_WhenAnImageIsInsertedDuringSave', () => {
    let state = createNewsEditorState({ initial: LOADED, initialNotice: null })
    state = newsEditorReducer(state, { type: 'mutation-started', pending: 'saving', submitted: state.fields })
    state = newsEditorReducer(state, { type: 'image-inserted', media: PHOTO })
    state = newsEditorReducer(state, { type: 'field-changed', field: 'bodyMarkdown', value: 'Gõ trong lúc lưu' })

    state = newsEditorReducer(state, {
      type: 'news-saved',
      news: { value: draftNews({ revision: 2, media: { [DRAWING.id]: DRAWING } }), etag: '"2"' },
      notice: 'saved',
    })

    expect(state.media).toEqual({ [DRAWING.id]: DRAWING, [PHOTO.id]: PHOTO })
  })
})
