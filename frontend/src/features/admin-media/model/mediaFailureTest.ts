import { describe, expect, it } from 'vitest'

import { ApiError } from '../../../shared/api/httpClient'
import { toMediaFailure } from './mediaFailure'

function apiError(status: number, code: string | null = null, errors?: unknown): ApiError {
  return new ApiError(status, code === null ? null : { code, requestId: 'req-1', errors }, null)
}

describe('toMediaFailure', () => {
  it('toMediaFailure_ShouldReportTooLargeFile_WhenServerAnswers413', () => {
    expect(toMediaFailure(apiError(413, 'REQUEST_TOO_LARGE'))).toMatchObject({
      kind: 'file',
      message: expect.stringContaining('15 MiB'),
    })
  })

  it.each([
    ['UNSUPPORTED_IMAGE_TYPE', 'JPEG, PNG, WebP hoặc SVG'],
    ['IMAGE_UNREADABLE', 'Không đọc được ảnh'],
    ['IMAGE_TOO_LARGE_DIMENSIONS', '40 megapixel'],
  ])('toMediaFailure_ShouldReportFileProblem_WhenCodeIs%s', (code, text) => {
    expect(toMediaFailure(apiError(422, code))).toMatchObject({ kind: 'file', message: expect.stringContaining(text) })
  })

  it('toMediaFailure_ShouldListEveryForbiddenElement_WhenSvgIsNotAllowed', () => {
    const failure = toMediaFailure(
      apiError(422, 'SVG_NOT_ALLOWED', [
        { field: 'script', code: 'ELEMENT_NOT_ALLOWED', message: 'script is not allowed.' },
        { field: 'onclick', code: 'ATTRIBUTE_NOT_ALLOWED', message: 'onclick is not allowed.' },
      ]),
    )

    expect(failure).toEqual({ kind: 'svg', violations: ['script', 'onclick'] })
  })

  it('toMediaFailure_ShouldPointAtEachWrongBox_WhenValidationFails', () => {
    const failure = toMediaFailure(
      apiError(422, 'VALIDATION_FAILED', [
        { field: 'credit', code: 'REQUIRED', message: 'Credit is required for this license.' },
        { field: 'sourceUrl', code: 'INVALID', message: 'Source URL must be an https URL.' },
      ]),
    )

    expect(failure).toEqual({
      kind: 'fields',
      fields: { credit: expect.any(String), sourceUrl: expect.any(String) },
    })
  })

  it('toMediaFailure_ShouldGiveGeneralMessage_WhenValidationNamesNoKnownBox', () => {
    const failure = toMediaFailure(
      apiError(422, 'VALIDATION_FAILED', [{ field: 'metadata', code: 'REQUIRED', message: 'Metadata is required.' }]),
    )

    expect(failure.kind).toBe('general')
  })

  it('toMediaFailure_ShouldReportImageInUse_WhenDeleteIsRefused', () => {
    expect(toMediaFailure(apiError(409, 'MEDIA_IN_USE'))).toEqual({ kind: 'in-use' })
  })

  it('toMediaFailure_ShouldReportMissingImage_WhenServerAnswersNotFound', () => {
    expect(toMediaFailure(apiError(404, 'MEDIA_NOT_FOUND'))).toEqual({ kind: 'not-found' })
  })

  it('toMediaFailure_ShouldReportExpiredSession_WhenAuthenticationIsMissing', () => {
    expect(toMediaFailure(apiError(401, 'AUTHENTICATION_REQUIRED'))).toEqual({ kind: 'session-expired' })
  })

  it('toMediaFailure_ShouldAskToRepeat_WhenCsrfProofIsInvalid', () => {
    expect(toMediaFailure(apiError(403, 'CSRF_INVALID'))).toEqual({ kind: 'session-renewed' })
  })

  it('toMediaFailure_ShouldGiveRequestId_WhenServerFails', () => {
    expect(toMediaFailure(apiError(500, 'INTERNAL_ERROR'))).toMatchObject({
      kind: 'general',
      message: expect.stringContaining('Mã tra cứu: req-1.'),
    })
  })

  it('toMediaFailure_ShouldReportTechnicalFailure_WhenNoResponseArrives', () => {
    expect(toMediaFailure(apiError(0))).toMatchObject({
      kind: 'general',
      message: expect.stringContaining('Không kết nối được máy chủ'),
    })
  })

  it('toMediaFailure_ShouldReportTechnicalFailure_WhenErrorIsNotAnApiError', () => {
    expect(toMediaFailure(new Error('boom')).kind).toBe('general')
  })
})
