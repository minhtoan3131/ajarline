import { useId, useState } from 'react'

import { toMediaRef, type MediaRef } from '../../../shared/media/mediaRef'
import { MediaPicker } from './MediaPicker'
import { MediaPreview } from './MediaPreview'

const PREVIEW_SIZES = '160px'

export interface MediaPickerFieldProps {
  label: string
  value: MediaRef | null
  onChange: (value: MediaRef | null) => void
  error?: string | null
  disabled?: boolean
  hint?: string
}

/** A form field that holds one image of the library, or none. */
export function MediaPickerField({
  label,
  value,
  onChange,
  error = null,
  disabled = false,
  hint,
}: MediaPickerFieldProps) {
  const id = useId()
  const [choosing, setChoosing] = useState(false)
  const hintId = `${id}-hint`
  const errorId = `${id}-error`
  const describedBy = [hint === undefined ? null : hintId, error === null ? null : errorId]
    .filter((part) => part !== null)
    .join(' ')

  return (
    <div
      className="admin-field media-picker-field"
      role="group"
      aria-labelledby={`${id}-label`}
      aria-describedby={describedBy === '' ? undefined : describedBy}
    >
      <span id={`${id}-label`} className="media-picker-field-label">
        {label}
      </span>
      {value === null ? (
        <p className="media-picker-field-empty">Chưa chọn ảnh.</p>
      ) : (
        <div className="media-picker-field-preview">
          <div className="media-picker-field-thumb">
            <MediaPreview media={value} sizes={PREVIEW_SIZES} />
          </div>
          <p className="admin-field-hint">{describeChoice(value)}</p>
        </div>
      )}
      <div className="media-picker-field-actions">
        <button type="button" className="admin-button" disabled={disabled} onClick={() => setChoosing(true)}>
          {value === null ? 'Chọn ảnh' : 'Đổi ảnh'}
        </button>
        {value !== null && (
          <button type="button" className="admin-button admin-button-quiet" disabled={disabled} onClick={() => onChange(null)}>
            Bỏ ảnh
          </button>
        )}
      </div>
      {hint !== undefined && (
        <p id={hintId} className="admin-field-hint">
          {hint}
        </p>
      )}
      {error !== null && (
        <p id={errorId} className="admin-field-error">
          Lỗi: {error}
        </p>
      )}
      {choosing && (
        <MediaPicker
          onClose={() => setChoosing(false)}
          onSelect={(media) => {
            setChoosing(false)
            onChange(toMediaRef(media))
          }}
        />
      )}
    </div>
  )
}

/** Words that tell images apart. A `MediaRef` has no alt, so size and credit are what is known. */
function describeChoice(media: MediaRef): string {
  const size = `${media.width} × ${media.height}`
  return media.credit === null ? size : `${size} · ${media.credit.text}`
}
