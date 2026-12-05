import type { MediaPayload } from '../types'
import type { MediaFormValues } from './mediaForm'

function emptyToNull(value: string): string | null {
  const trimmed = value.trim()
  return trimmed === '' ? null : trimmed
}

/** Every key is present. An empty box is null, as the server expects (ACD-5). */
export function toMediaPayload(values: MediaFormValues): MediaPayload {
  return {
    license: values.license === '' ? null : values.license,
    credit: emptyToNull(values.credit),
    sourceUrl: emptyToNull(values.sourceUrl),
    altDefault: emptyToNull(values.altDefault),
    note: emptyToNull(values.note),
  }
}

/** Builds the upload body: the image part and the metadata part. */
export function buildMediaFormData(file: File, values: MediaFormValues): FormData {
  const formData = new FormData()
  formData.append('file', file)
  // The part needs its own content type, or the server reads it as plain text.
  formData.append('metadata', new Blob([JSON.stringify(toMediaPayload(values))], { type: 'application/json' }))
  return formData
}
