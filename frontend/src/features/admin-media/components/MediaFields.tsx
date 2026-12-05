import { useId, type ReactNode } from 'react'

import type { MediaFormErrors, MediaFormValues } from '../model/mediaForm'
import { isMediaLicense, MEDIA_LICENSES, MEDIA_LICENSE_LABELS } from '../types'

export interface MediaFieldsProps {
  values: MediaFormValues
  errors: MediaFormErrors
  disabled: boolean
  onChange: (changes: Partial<MediaFormValues>) => void
}

/** The five boxes that describe one image. They keep the typed text on every failure. */
export function MediaFields({ values, errors, disabled, onChange }: MediaFieldsProps) {
  return (
    <>
      <MediaField
        label="Giấy phép"
        error={errors.license}
        disabled={disabled}
        hint="Ảnh không phải của mình cần ghi credit và địa chỉ nguồn."
      >
        {(control) => (
          <select
            {...control}
            value={values.license}
            onChange={(event) => onChange({ license: isMediaLicense(event.target.value) ? event.target.value : '' })}
          >
            <option value="">Chọn giấy phép…</option>
            {MEDIA_LICENSES.map((license) => (
              <option key={license} value={license}>
                {MEDIA_LICENSE_LABELS[license]}
              </option>
            ))}
          </select>
        )}
      </MediaField>
      <MediaField label="Credit" error={errors.credit} disabled={disabled} hint="Tên tác giả hoặc nơi lấy ảnh, tối đa 300 ký tự.">
        {(control) => (
          <input
            type="text"
            {...control}
            maxLength={300}
            value={values.credit}
            onChange={(event) => onChange({ credit: event.target.value })}
          />
        )}
      </MediaField>
      <MediaField label="Địa chỉ nguồn" error={errors.sourceUrl} disabled={disabled} hint="Đường dẫn https tới trang gốc của ảnh.">
        {(control) => (
          <input
            type="text"
            inputMode="url"
            {...control}
            maxLength={2048}
            value={values.sourceUrl}
            onChange={(event) => onChange({ sourceUrl: event.target.value })}
          />
        )}
      </MediaField>
      <MediaField
        label="Alt mặc định"
        error={errors.altDefault}
        disabled={disabled}
        hint="Mô tả ngắn cho người đọc bằng trình đọc màn hình, tối đa 300 ký tự. Mỗi chỗ dùng có thể đặt alt riêng."
      >
        {(control) => (
          <input
            type="text"
            {...control}
            maxLength={300}
            value={values.altDefault}
            onChange={(event) => onChange({ altDefault: event.target.value })}
          />
        )}
      </MediaField>
      <MediaField label="Ghi chú" error={errors.note} disabled={disabled} hint="Chỉ Admin thấy, tối đa 2000 ký tự.">
        {(control) => (
          <textarea
            rows={3}
            {...control}
            maxLength={2000}
            value={values.note}
            onChange={(event) => onChange({ note: event.target.value })}
          />
        )}
      </MediaField>
    </>
  )
}

interface ControlProps {
  id: string
  className: string
  disabled: boolean
  'aria-invalid': boolean
  'aria-describedby': string | undefined
}

interface MediaFieldProps {
  label: string
  hint: string
  error: string | undefined
  disabled: boolean
  /** Draws the control with the id and the accessibility attributes this wrapper made. */
  children: (control: ControlProps) => ReactNode
}

function MediaField({ label, hint, error, disabled, children }: MediaFieldProps) {
  const id = useId()
  const hintId = `${id}-hint`
  const errorId = `${id}-error`
  const describedBy = error === undefined ? hintId : `${hintId} ${errorId}`

  return (
    <div className="admin-field">
      <label htmlFor={id}>{label}</label>
      {children({
        id,
        className: 'admin-input',
        disabled,
        'aria-invalid': error !== undefined,
        'aria-describedby': describedBy,
      })}
      <p id={hintId} className="admin-field-hint">
        {hint}
      </p>
      {error !== undefined && (
        <p id={errorId} className="admin-field-error">
          Lỗi: {error}
        </p>
      )}
    </div>
  )
}
