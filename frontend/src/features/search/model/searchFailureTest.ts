import { describe, expect, it } from 'vitest'

import { ApiError } from '../../../shared/api/httpClient'
import { describeSearchFailure } from './searchFailure'

function apiError(status: number, code: string | null): ApiError {
  return new ApiError(status, code === null ? null : { code }, null)
}

describe('describeSearchFailure', () => {
  it('describeSearchFailure_ShouldReturnQuery_WhenTheQueryIsInvalid', () => {
    expect(describeSearchFailure(apiError(400, 'INVALID_SEARCH_QUERY'))).toBe('query')
  })

  it('describeSearchFailure_ShouldReturnTypes_WhenATypeIsInvalid', () => {
    expect(describeSearchFailure(apiError(400, 'INVALID_RESULT_TYPE'))).toBe('types')
  })

  it('describeSearchFailure_ShouldReturnGeneral_WhenAnotherBadRequestCodeComes', () => {
    expect(describeSearchFailure(apiError(400, 'INVALID_PAGE'))).toBe('general')
    expect(describeSearchFailure(apiError(400, null))).toBe('general')
  })

  it('describeSearchFailure_ShouldReturnGeneral_WhenTheServerOrTheNetworkFails', () => {
    expect(describeSearchFailure(apiError(500, 'INTERNAL_ERROR'))).toBe('general')
    expect(describeSearchFailure(apiError(503, 'RETRIEVAL_UNAVAILABLE'))).toBe('general')
    expect(describeSearchFailure(apiError(0, null))).toBe('general')
  })

  it('describeSearchFailure_ShouldReturnGeneral_WhenTheErrorIsNotAnApiError', () => {
    expect(describeSearchFailure(new Error('boom'))).toBe('general')
  })
})
