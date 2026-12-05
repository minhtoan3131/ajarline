import { describe, expect, it } from 'vitest'

import { rasterMedia, svgMedia } from '../fixture/mediaAdminFixture'

import {
  checkUploadFile,
  formValuesOf,
  sameMediaForm,
  EMPTY_MEDIA_FORM,
  MAX_UPLOAD_BYTES,
  validateMediaForm,
  type MediaFormValues,
} from './mediaForm'

function values(changes: Partial<MediaFormValues> = {}): MediaFormValues {
  return { ...EMPTY_MEDIA_FORM, license: 'OWN', ...changes }
}

function fileOfSize(size: number): File {
  const file = new File(['x'], 'a.jpg', { type: 'image/jpeg' })
  // Only the size matters here; a real file of this size is not needed.
  Object.defineProperty(file, 'size', { value: size })
  return file
}

describe('checkUploadFile', () => {
  it('checkUploadFile_ShouldAskForFile_WhenNoFileIsChosen', () => {
    expect(checkUploadFile(null)).not.toBeNull()
  })

  it('checkUploadFile_ShouldAcceptFile_WhenSizeIsExactlyTheLimit', () => {
    expect(checkUploadFile(fileOfSize(MAX_UPLOAD_BYTES))).toBeNull()
  })

  it('checkUploadFile_ShouldRejectFile_WhenSizeIsOverTheLimit', () => {
    expect(checkUploadFile(fileOfSize(MAX_UPLOAD_BYTES + 1))).not.toBeNull()
  })
})

describe('validateMediaForm', () => {
  it('validateMediaForm_ShouldAskForLicense_WhenNoLicenseIsChosen', () => {
    expect(Object.keys(validateMediaForm(values({ license: '' })))).toEqual(['license'])
  })

  it('validateMediaForm_ShouldAcceptOwnImage_WhenCreditAndSourceAreEmpty', () => {
    expect(validateMediaForm(values())).toEqual({})
  })

  it('validateMediaForm_ShouldRequireCreditAndSource_WhenLicenseIsNotOwn', () => {
    const errors = validateMediaForm(values({ license: 'CC_BY' }))

    expect(Object.keys(errors).sort()).toEqual(['credit', 'sourceUrl'])
  })

  it('validateMediaForm_ShouldTreatSpacesAsEmpty_WhenCreditHasOnlySpaces', () => {
    const errors = validateMediaForm(values({ license: 'CC0', credit: '   ', sourceUrl: 'https://example.com' }))

    expect(Object.keys(errors)).toEqual(['credit'])
  })

  it('validateMediaForm_ShouldRejectSource_WhenItIsNotHttps', () => {
    const errors = validateMediaForm(values({ sourceUrl: 'http://example.com/a' }))

    expect(Object.keys(errors)).toEqual(['sourceUrl'])
  })

  it('validateMediaForm_ShouldAcceptFullValues_WhenLicenseIsNotOwnAndSourceIsHttps', () => {
    const errors = validateMediaForm(
      values({ license: 'UNSPLASH', credit: 'Lan Anh', sourceUrl: 'https://unsplash.com/photos/a' }),
    )

    expect(errors).toEqual({})
  })
})

describe('formValuesOf', () => {
  it('formValuesOf_ShouldCopyCreditAndSource_WhenImageHasCredit', () => {
    expect(formValuesOf(rasterMedia())).toEqual({
      license: 'CC_BY',
      credit: 'Lan Anh',
      sourceUrl: 'https://example.com/lan-anh',
      altDefault: 'Bàn làm việc có đèn',
      note: '',
    })
  })

  it('formValuesOf_ShouldGiveEmptyStrings_WhenImageHasNoCreditAltOrNote', () => {
    expect(formValuesOf(svgMedia())).toEqual({ ...EMPTY_MEDIA_FORM, license: 'OWN' })
  })
})

describe('sameMediaForm', () => {
  it('sameMediaForm_ShouldBeTrue_WhenEveryValueIsEqual', () => {
    expect(sameMediaForm(formValuesOf(rasterMedia()), formValuesOf(rasterMedia()))).toBe(true)
  })

  it('sameMediaForm_ShouldBeFalse_WhenOneValueDiffers', () => {
    const stored = formValuesOf(rasterMedia())

    expect(sameMediaForm(stored, { ...stored, note: 'Dùng cho bài Maven' })).toBe(false)
  })
})
