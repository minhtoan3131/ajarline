import type { MediaAdmin, MediaLicense } from '../types'

export const MAX_UPLOAD_MEBIBYTES = 15

/** The server limit for the whole upload request. */
export const MAX_UPLOAD_BYTES = MAX_UPLOAD_MEBIBYTES * 1024 * 1024

/** Values of the form. An empty box is an empty string, never null. */
export interface MediaFormValues {
  license: MediaLicense | ''
  credit: string
  sourceUrl: string
  altDefault: string
  note: string
}

export const EMPTY_MEDIA_FORM: MediaFormValues = {
  license: '',
  credit: '',
  sourceUrl: '',
  altDefault: '',
  note: '',
}

export const MEDIA_FORM_FIELDS: readonly (keyof MediaFormValues)[] = [
  'license',
  'credit',
  'sourceUrl',
  'altDefault',
  'note',
]

export type MediaFormField = keyof MediaFormValues

/** One message for each wrong box. `file` is the chosen image. */
export type MediaFormErrors = Partial<Record<MediaFormField | 'file', string>>

/** Tells why the chosen file cannot be sent, or null when it can. */
export function checkUploadFile(file: File | null): string | null {
  if (file === null) {
    return 'Hãy chọn một ảnh.'
  }
  if (file.size > MAX_UPLOAD_BYTES) {
    return `Ảnh vượt ${MAX_UPLOAD_MEBIBYTES} MiB nên không tải lên được.`
  }
  return null
}

/**
 * Early check of the typed values. The server checks them again and decides.
 * Spaces alone count as empty, like on the server.
 */
export function validateMediaForm(values: MediaFormValues): MediaFormErrors {
  const errors: MediaFormErrors = {}
  if (values.license === '') {
    errors.license = 'Hãy chọn giấy phép.'
  } else if (values.license !== 'OWN') {
    if (values.credit.trim() === '') {
      errors.credit = 'Giấy phép này cần ghi credit.'
    }
    if (values.sourceUrl.trim() === '') {
      errors.sourceUrl = 'Giấy phép này cần địa chỉ nguồn.'
    }
  }
  const sourceUrl = values.sourceUrl.trim()
  if (errors.sourceUrl === undefined && sourceUrl !== '' && !sourceUrl.toLowerCase().startsWith('https://')) {
    errors.sourceUrl = 'Địa chỉ nguồn phải bắt đầu bằng https://.'
  }
  return errors
}

/** Form values of a stored image. An empty value is an empty string, as in a new form. */
export function formValuesOf(media: MediaAdmin): MediaFormValues {
  return {
    license: media.license,
    credit: media.credit?.text ?? '',
    sourceUrl: media.sourceUrl ?? '',
    altDefault: media.altDefault ?? '',
    note: media.note ?? '',
  }
}

export function sameMediaForm(left: MediaFormValues, right: MediaFormValues): boolean {
  return MEDIA_FORM_FIELDS.every((field) => left[field] === right[field])
}
