import { describe, expect, it } from 'vitest'

import { ApiError } from '../../../shared/api/httpClient'
import { imageAltMessage, markdownImageMessage } from './markdownImageFailure'

function validationError(errors: { field: string; code: string; message: string }[], status = 422): ApiError {
  return new ApiError(status, { code: 'VALIDATION_FAILED', requestId: 'r', errors }, null)
}

describe('markdownImageMessage', () => {
  it('markdownImageMessage_ShouldListTheRejectedSources_WhenSourcesAreNotAllowed', () => {
    const error = validationError([
      { field: 'bodyMarkdown', code: 'IMAGE_SOURCE_NOT_ALLOWED', message: 'This image source is not allowed: https://a.example/x.png' },
      { field: 'bodyMarkdown', code: 'IMAGE_SOURCE_NOT_ALLOWED', message: 'This image source is not allowed: /images/y.png' },
    ])

    expect(markdownImageMessage(error, 'bodyMarkdown')).toBe(
      'Chỉ dùng ảnh của thư viện. Ảnh không hợp lệ: https://a.example/x.png, /images/y.png.',
    )
  })

  it('markdownImageMessage_ShouldListTheMissingImages_WhenImagesAreNotInTheLibrary', () => {
    const error = validationError([{ field: 'overviewMarkdown', code: 'MEDIA_NOT_FOUND', message: 'The image is not in the library: media:abc' }])

    expect(markdownImageMessage(error, 'overviewMarkdown')).toBe('Ảnh không còn trong thư viện. Ảnh bị thiếu: media:abc.')
  })

  it('markdownImageMessage_ShouldJoinBothParts_WhenBothKindsOfErrorExist', () => {
    const error = validationError([
      { field: 'bodyMarkdown', code: 'IMAGE_SOURCE_NOT_ALLOWED', message: 'This image source is not allowed: https://a.example/x.png' },
      { field: 'bodyMarkdown', code: 'MEDIA_NOT_FOUND', message: 'The image is not in the library: media:abc' },
    ])

    expect(markdownImageMessage(error, 'bodyMarkdown')).toBe(
      'Chỉ dùng ảnh của thư viện. Ảnh không hợp lệ: https://a.example/x.png. Ảnh không còn trong thư viện. Ảnh bị thiếu: media:abc.',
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

describe('markdownImageMessage without an image', () => {
  it('markdownImageMessage_ShouldGiveTheRuleOnly_WhenServerNamesNoImage', () => {
    const error = validationError([{ field: 'bodyMarkdown', code: 'MEDIA_NOT_FOUND', message: 'The image is not in the library.' }])

    expect(markdownImageMessage(error, 'bodyMarkdown')).toBe('Ảnh không còn trong thư viện.')
  })
})

describe('imageAltMessage', () => {
  it('imageAltMessage_ShouldTellTheAdminHowToFindTheImage_WhenAnImageHasNoAlt', () => {
    expect(imageAltMessage()).toBe(
      'Mọi ảnh trong bài phải có mô tả (alt) trước khi xuất bản. Tìm đoạn có dạng ![](media:…) trong ô Markdown và điền mô tả vào giữa dấu ngoặc vuông.',
    )
  })
})
