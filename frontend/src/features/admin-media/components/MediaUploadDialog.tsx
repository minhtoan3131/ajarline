import { useEffect, useId, useRef, useState } from 'react'

import { AdminDialog } from '../../../shared/ui/AdminDialog'
import type { UploadResult } from '../api/adminMediaApi'
import type { MediaFailure } from '../model/mediaFailure'
import {
  checkUploadFile,
  EMPTY_MEDIA_FORM,
  MAX_UPLOAD_MEBIBYTES,
  validateMediaForm,
  type MediaFormErrors,
  type MediaFormField,
  type MediaFormValues,
} from '../model/mediaForm'
import { formatBytes } from '../model/mediaFormat'
import { useUploadMedia } from '../useUploadMedia'
import { MediaFields } from './MediaFields'
import { MediaFailureMessage } from './MediaMessages'

const ACCEPTED_TYPES = 'image/jpeg,image/png,image/webp,image/svg+xml'

export interface MediaUploadDialogProps {
  onClose: () => void
  /** Called once with the stored image, after the server answered 201 or 200. */
  onUploaded: (result: UploadResult) => void
}

/** Address of the chosen file for a preview. It is released when the file changes or the dialog closes. */
function useObjectUrl(file: File | null): string | null {
  const [url, setUrl] = useState<string | null>(null)

  useEffect(() => {
    if (file === null) {
      setUrl(null)
      return undefined
    }
    const created = URL.createObjectURL(file)
    setUrl(created)
    return () => URL.revokeObjectURL(created)
  }, [file])

  return url
}

function withoutErrors(errors: MediaFormErrors, fields: readonly (MediaFormField | 'file')[]): MediaFormErrors {
  const next = { ...errors }
  for (const field of fields) {
    delete next[field]
  }
  return next
}

export function MediaUploadDialog({ onClose, onUploaded }: MediaUploadDialogProps) {
  const { pending, upload } = useUploadMedia()
  const fileInputRef = useRef<HTMLInputElement>(null)
  const fileInputId = useId()
  const [file, setFile] = useState<File | null>(null)
  const [values, setValues] = useState<MediaFormValues>(EMPTY_MEDIA_FORM)
  const [errors, setErrors] = useState<MediaFormErrors>({})
  const [failure, setFailure] = useState<MediaFailure | null>(null)
  const previewUrl = useObjectUrl(file)

  function chooseFile(chosen: File | null) {
    setFile(chosen)
    setErrors((current) => withoutErrors(current, ['file']))
    setFailure(null)
  }

  function changeValues(changes: Partial<MediaFormValues>) {
    setValues((current) => ({ ...current, ...changes }))
    // Editing a box clears the error of that box only.
    setErrors((current) => withoutErrors(current, Object.keys(changes) as MediaFormField[]))
  }

  async function submit() {
    if (pending) {
      return
    }
    const found: MediaFormErrors = validateMediaForm(values)
    const fileError = checkUploadFile(file)
    if (fileError !== null) {
      found.file = fileError
    }
    setFailure(null)
    setErrors(found)
    if (file === null || Object.keys(found).length > 0) {
      return
    }

    const outcome = await upload(file, values)
    if (outcome.status === 'uploaded') {
      onUploaded(outcome.result)
      return
    }
    // A failure about boxes or the file belongs next to them; the rest goes to the top.
    if (outcome.failure.kind === 'fields') {
      setErrors(outcome.failure.fields)
    } else if (outcome.failure.kind === 'file') {
      setErrors({ file: outcome.failure.message })
    } else {
      setFailure(outcome.failure)
    }
  }

  const fileError = errors.file
  const fileDescribedBy = fileError === undefined ? `${fileInputId}-hint` : `${fileInputId}-hint ${fileInputId}-error`

  return (
    <AdminDialog title="Tải ảnh lên" size="large" onClose={onClose} closeDisabled={pending} initialFocus={fileInputRef}>
      <MediaFailureMessage failure={failure} />
      <form
        noValidate
        onSubmit={(event) => {
          event.preventDefault()
          void submit()
        }}
      >
        <div className="media-upload-layout">
          <div className="media-upload-file">
            <div className="admin-field">
              <label htmlFor={fileInputId}>Ảnh</label>
              <input
                ref={fileInputRef}
                id={fileInputId}
                type="file"
                accept={ACCEPTED_TYPES}
                disabled={pending}
                aria-invalid={fileError !== undefined}
                aria-describedby={fileDescribedBy}
                onChange={(event) => chooseFile(event.target.files?.[0] ?? null)}
              />
              <p id={`${fileInputId}-hint`} className="admin-field-hint">
                JPEG, PNG, WebP hoặc SVG, tối đa {MAX_UPLOAD_MEBIBYTES} MiB.
              </p>
              {fileError !== undefined && (
                <p id={`${fileInputId}-error`} className="admin-field-error">
                  Lỗi: {fileError}
                </p>
              )}
            </div>
            {file !== null && previewUrl !== null && (
              <figure className="media-upload-preview">
                <img src={previewUrl} alt="Xem trước ảnh đã chọn" />
                <figcaption>{formatBytes(file.size)}</figcaption>
              </figure>
            )}
          </div>
          <div className="media-upload-fields">
            <MediaFields values={values} errors={errors} disabled={pending} onChange={changeValues} />
          </div>
        </div>
        <div className="admin-dialog-footer">
          <div className="admin-dialog-footer-actions">
            <button type="button" className="admin-button" disabled={pending} onClick={onClose}>
              Hủy
            </button>
            <button type="submit" className="admin-button admin-button-primary" disabled={pending}>
              {pending ? 'Đang tải lên…' : 'Tải lên'}
            </button>
          </div>
        </div>
      </form>
    </AdminDialog>
  )
}
