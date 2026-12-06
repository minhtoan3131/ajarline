import { describe, expect, it } from 'vitest'

import { ApiError } from '../../../shared/api/httpClient'
import { MEDIA_MISSING_MESSAGE } from '../../admin-media/model/mediaFieldError'
import { toNewsEditorFailure } from './newsEditorFailure'

function apiError(status: number, code: string): ApiError {
  return new ApiError(status, { code, requestId: 'req-1' }, null)
}

describe('toNewsEditorFailure', () => {
  it('toNewsEditorFailure_ShouldPointAtSourceBlock_WhenSourceIsRequired', () => {
    expect(toNewsEditorFailure(apiError(422, 'NEWS_SOURCE_REQUIRED'))).toMatchObject({ kind: 'field', field: 'source' })
  })

  it('toNewsEditorFailure_ShouldPointAtBody_WhenBodyIsRequired', () => {
    expect(toNewsEditorFailure(apiError(422, 'NEWS_BODY_REQUIRED'))).toMatchObject({
      kind: 'field',
      field: 'bodyMarkdown',
    })
  })

  it('toNewsEditorFailure_ShouldPointAtSummary_WhenSummaryIsRequired', () => {
    expect(toNewsEditorFailure(apiError(422, 'CONTENT_SUMMARY_REQUIRED'))).toMatchObject({
      kind: 'field',
      field: 'summary',
    })
  })

  it.each(['SLUG_CONFLICT', 'SLUG_IMMUTABLE_AFTER_PUBLICATION'])('toNewsEditorFailure_ShouldPointAtSlug_When%s', (code) => {
    expect(toNewsEditorFailure(apiError(409, code))).toMatchObject({ kind: 'field', field: 'slug' })
  })

  it.each(['TOPIC_REFERENCE_NOT_FOUND', 'INACTIVE_TOPIC_ASSIGNMENT'])(
    'toNewsEditorFailure_ShouldPointAtTopics_When%s',
    (code) => {
      expect(toNewsEditorFailure(apiError(422, code))).toMatchObject({ kind: 'field', field: 'topicIds' })
    },
  )

  it('toNewsEditorFailure_ShouldShowServerDetail_WhenValidationFails', () => {
    const error = new ApiError(422, { code: 'VALIDATION_FAILED', detail: 'source.url is not valid.', requestId: 'r' }, null)

    expect(toNewsEditorFailure(error)).toMatchObject({
      kind: 'general',
      message: expect.stringContaining('source.url is not valid.'),
    })
  })

  it('toNewsEditorFailure_ShouldPointAtCover_WhenTheCoverImageIsNotInTheLibrary', () => {
    const error = new ApiError(
      422,
      {
        code: 'VALIDATION_FAILED',
        requestId: 'r',
        errors: [{ field: 'coverMediaId', code: 'MEDIA_NOT_FOUND', message: 'Image not found.' }],
      },
      null,
    )

    expect(toNewsEditorFailure(error)).toEqual({ kind: 'field', field: 'cover', message: MEDIA_MISSING_MESSAGE })
  })

  it('toNewsEditorFailure_ShouldStayGeneral_WhenValidationNamesAnotherField', () => {
    const error = new ApiError(
      422,
      {
        code: 'VALIDATION_FAILED',
        requestId: 'r',
        errors: [{ field: 'title', code: 'REQUIRED', message: 'Title is required.' }],
      },
      null,
    )

    expect(toNewsEditorFailure(error)).toMatchObject({ kind: 'general' })
  })

  it('toNewsEditorFailure_ShouldReturnGeneral_WhenCodeIsUnknown', () => {
    expect(toNewsEditorFailure(apiError(422, 'SOMETHING_NEW'))).toMatchObject({ kind: 'general' })
  })

  it('toNewsEditorFailure_ShouldReturnGeneral_WhenPublicationStateIsInvalid', () => {
    expect(toNewsEditorFailure(apiError(409, 'INVALID_PUBLICATION_STATE'))).toMatchObject({ kind: 'general' })
  })

  it('toNewsEditorFailure_ShouldReturnConflict_WhenRevisionIsStale', () => {
    expect(toNewsEditorFailure(apiError(412, 'REVISION_CONFLICT'))).toEqual({ kind: 'conflict' })
  })

  it('toNewsEditorFailure_ShouldReturnSessionExpired_WhenStatusIs401', () => {
    expect(toNewsEditorFailure(apiError(401, 'AUTHENTICATION_REQUIRED'))).toEqual({ kind: 'session-expired' })
  })

  it('toNewsEditorFailure_ShouldPointAtBody_WhenAnImageIsNotInTheLibrary', () => {
    const error = new ApiError(
      422,
      {
        code: 'VALIDATION_FAILED',
        requestId: 'r',
        errors: [{ field: 'bodyMarkdown', code: 'MEDIA_NOT_FOUND', message: 'The image is not in the library: media:abc' }],
      },
      null,
    )

    expect(toNewsEditorFailure(error)).toEqual({
      kind: 'field',
      field: 'bodyMarkdown',
      message: 'Ảnh không còn trong thư viện. Ảnh bị thiếu: media:abc.',
    })
  })

  it('toNewsEditorFailure_ShouldShowAGeneralMessage_WhenAnImageHasNoAlt', () => {
    const error = new ApiError(422, { code: 'CONTENT_IMAGE_ALT_REQUIRED', detail: 'media:abc', requestId: 'req-1' }, null)

    expect(toNewsEditorFailure(error)).toMatchObject({ kind: 'general' })
    expect(toNewsEditorFailure(error)).toHaveProperty('message', expect.stringContaining('mô tả (alt)'))
  })
})
