import { describe, expect, it } from 'vitest'

import { ApiError } from '../../../shared/api/httpClient'
import { isMediaMissing } from './mediaFieldError'

function validationError(field: string, code = 'MEDIA_NOT_FOUND'): ApiError {
  return new ApiError(
    422,
    { code: 'VALIDATION_FAILED', requestId: 'req-1', errors: [{ field, code, message: 'Image not found.' }] },
    null,
  )
}

describe('isMediaMissing', () => {
  it('isMediaMissing_ShouldBeTrue_WhenTheFieldHasMediaNotFound', () => {
    expect(isMediaMissing(validationError('coverMediaId'), 'coverMediaId')).toBe(true)
  })

  it('isMediaMissing_ShouldBeFalse_WhenAnotherFieldHasTheError', () => {
    expect(isMediaMissing(validationError('pictureMediaId'), 'coverMediaId')).toBe(false)
  })

  it('isMediaMissing_ShouldBeFalse_WhenTheCodeOfTheFieldIsDifferent', () => {
    expect(isMediaMissing(validationError('coverMediaId', 'SOMETHING_ELSE'), 'coverMediaId')).toBe(false)
  })

  it('isMediaMissing_ShouldBeFalse_WhenThereAreNoFieldErrors', () => {
    const error = new ApiError(422, { code: 'VALIDATION_FAILED', requestId: 'req-1' }, null)

    expect(isMediaMissing(error, 'coverMediaId')).toBe(false)
  })
})
