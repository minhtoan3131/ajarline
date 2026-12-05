import { describe, expect, it } from 'vitest'

import { EMPTY_MEDIA_FORM, type MediaFormValues } from './mediaForm'
import { buildMediaFormData, toMediaPayload } from './mediaPayload'

function values(changes: Partial<MediaFormValues> = {}): MediaFormValues {
  return { ...EMPTY_MEDIA_FORM, license: 'OWN', ...changes }
}

function readText(blob: Blob): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader()
    reader.onload = () => resolve(String(reader.result))
    reader.onerror = () => reject(reader.error)
    reader.readAsText(blob)
  })
}

describe('toMediaPayload', () => {
  it('toMediaPayload_ShouldSendNullForEveryEmptyBox_WhenOnlyLicenseIsChosen', () => {
    expect(toMediaPayload(values())).toEqual({
      license: 'OWN',
      credit: null,
      sourceUrl: null,
      altDefault: null,
      note: null,
    })
  })

  it('toMediaPayload_ShouldTrimValues_WhenTheyHaveSpacesAround', () => {
    const payload = toMediaPayload(values({ credit: '  Lan Anh  ', note: '   ' }))

    expect(payload.credit).toBe('Lan Anh')
    expect(payload.note).toBeNull()
  })

  it('toMediaPayload_ShouldSendNullLicense_WhenNoLicenseIsChosen', () => {
    expect(toMediaPayload(values({ license: '' })).license).toBeNull()
  })
})

describe('buildMediaFormData', () => {
  it('buildMediaFormData_ShouldAddFilePartAndJsonMetadataPart_WhenFormIsFilled', async () => {
    const file = new File(['abc'], 'a.png', { type: 'image/png' })

    const formData = buildMediaFormData(file, values({ license: 'CC0', credit: 'Lan Anh', sourceUrl: 'https://e.com' }))

    expect(formData.get('file')).toBeInstanceOf(File)
    const metadata = formData.get('metadata') as Blob
    expect(metadata.type).toBe('application/json')
    expect(JSON.parse(await readText(metadata))).toEqual({
      license: 'CC0',
      credit: 'Lan Anh',
      sourceUrl: 'https://e.com',
      altDefault: null,
      note: null,
    })
  })
})
