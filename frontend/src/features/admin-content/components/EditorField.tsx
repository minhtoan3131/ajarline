import type { ChangeEvent, ReactNode, Ref } from 'react'

export interface EditorFieldProps {
  id: string
  label: string
  value: string
  error: string | null
  onChange: (value: string) => void
  hint?: string
  readOnly?: boolean
  rows?: number
  monospace?: boolean
  /** Reaches the `<textarea>`. It has no effect on a one-line field. */
  inputRef?: Ref<HTMLTextAreaElement>
  /** Buttons that act on the field. They sit between the label and the control. */
  toolbar?: ReactNode
}

/** A text input or textarea with its label, hint and error message. Without `rows` it is one line. */
export function EditorField({
  id,
  label,
  value,
  error,
  onChange,
  hint,
  readOnly = false,
  rows,
  monospace = false,
  inputRef,
  toolbar,
}: EditorFieldProps) {
  const hintId = `${id}-hint`
  const errorId = `${id}-error`
  const describedBy = [hint === undefined ? null : hintId, error === null ? null : errorId]
    .filter((part) => part !== null)
    .join(' ')
  const control = {
    id,
    value,
    readOnly,
    className: monospace ? 'admin-input admin-input-mono' : 'admin-input',
    'aria-invalid': error !== null,
    'aria-describedby': describedBy === '' ? undefined : describedBy,
    onChange: (event: ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) => onChange(event.target.value),
  }

  return (
    <div className="admin-field">
      <label htmlFor={id}>{label}</label>
      {toolbar !== undefined && <div className="admin-field-toolbar">{toolbar}</div>}
      {rows === undefined ? (
        <input type="text" {...control} />
      ) : (
        <textarea ref={inputRef} rows={rows} spellCheck={!monospace} {...control} />
      )}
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
    </div>
  )
}
