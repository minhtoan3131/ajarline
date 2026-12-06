import { describe, expect, it } from 'vitest'

import { ApiError } from '../../../shared/api/httpClient'
import { imageAltMessage, markdownImageMessage } from './markdownImageFailure'

function validationError(errors: { field: string; code: string; message: string }[], status = 422): ApiError {
  return new ApiError(status, { code: 'VALIDATION_FAILED', requestId: 'r', errors }, null)
}

describe('markdownImageMessage', () => {
  it('markdownImageMessage_ShouldListTheRejectedSources_WhenSourcesAreNotAllowed', () => {
    const error = validationError([
      { field: 'bodyMarkdown', code: 'IMAGE_SOURCE_NOT_ALLOWED', message: 'https://a.example/x.png' },
      { field: 'bodyMarkdown', code: 'IMAGE_SOURCE_NOT_ALLOWED', message: '/images/y.png' },
    ])

    expect(markdownImageMessage(error, 'bodyMarkdown')).toBe(
      'Chỉ dùng ảnh của thư viện. Ảnh không hợp lệ: https://a.example/x.png, /images/y.png.',
    )
  })

  it('markdownImageMessage_ShouldListTheMissingImages_WhenImagesAreNotInTheLibrary', () => {
    const error = validationError([{ field: 'overviewMarkdown', code: 'MEDIA_NOT_FOUND', message: 'media:abc' }])

    expect(markdownImageMessage(error, 'overviewMarkdown')).toBe('Ảnh không còn trong thư viện: media:abc.')
  })

  it('markdownImageMessage_ShouldJoinBothParts_WhenBothKindsOfErrorExist', () => {
    const error = validationError([
      { field: 'bodyMarkdown', code: 'IMAGE_SOURCE_NOT_ALLOWED', message: 'https://a.example/x.png' },
      { field: 'bodyMarkdown', code: 'MEDIA_NOT_FOUND', message: 'media:abc' },
    ])

    expect(markdownImageMessage(error, 'bodyMarkdown')).toBe(
      'Chỉ dùng ảnh của thư viện. Ảnh không hợp lệ: https://a.example/x.png. Ảnh không còn trong thư viện: media:abc.',
    )
  })

  it('markdownImageMessage_ShouldReturnNothing_WhenErrorsAreOfAnotherField', () => {
    const error = validationError([{ field: 'coverMediaId', code: 'MEDIA_NOT_FOUND', message: 'media:abc' }])

    expect(markdownImageMessage(error, 'bodyMarkdown')).toBeNull()
  })

  it('markdownImageMessage_ShouldReturnNothing_WhenStatusIsNotValidation', () => {
    const error = validationError([{ field: 'bodyMarkdown', code: 'MEDIA_NOT_FOUND', message: 'media:abc' }], 500)

    expect(markdownImageMessage(error, 'bodyMarkdown')).toBeNull()
  })
})

describe('imageAltMessage', () => {
  it('imageAltMessage_ShouldAddTheDetail_WhenServerNamesTheImage', () => {
    const error = new ApiError(422, { code: 'CONTENT_IMAGE_ALT_REQUIRED', detail: 'media:abc', requestId: 'r' }, null)

    expect(imageAltMessage(error)).toBe('Mọi ảnh trong bài phải có mô tả (alt) trước khi xuất bản. media:abc')
  })

  it('imageAltMessage_ShouldGiveTheRuleOnly_WhenServerSendsNoDetail', () => {
    const error = new ApiError(422, { code: 'CONTENT_IMAGE_ALT_REQUIRED', requestId: 'r' }, null)

    expect(imageAltMessage(error)).toBe('Mọi ảnh trong bài phải có mô tả (alt) trước khi xuất bản.')
  })
})
