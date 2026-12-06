import { useEffect, useLayoutEffect, useRef, useState } from 'react'

import { toMediaRef, type MediaRef } from '../../../shared/media/mediaRef'
import { MediaPicker } from '../../admin-media/components/MediaPicker'
import type { MediaAdmin } from '../../admin-media/types'
import { imageMarkdown, insertImage } from '../model/markdownImage'
import { EditorField } from './EditorField'

export interface MarkdownFieldProps {
  id: string
  label: string
  value: string
  error: string | null
  onChange: (value: string) => void
  rows: number
  /** True while a request runs. The Admin cannot insert an image then. */
  disabled?: boolean
  /** Called with the image that was inserted, so the preview can draw it before the text is saved. */
  onImageInserted?: (media: MediaRef) => void
}

/**
 * A Markdown text area with a button that inserts an image of the library at the caret.
 * The text is the only thing that changes: the image becomes part of the content when the form is saved.
 */
export function MarkdownField({
  id,
  label,
  value,
  error,
  onChange,
  rows,
  disabled = false,
  onImageInserted,
}: MarkdownFieldProps) {
  const textarea = useRef<HTMLTextAreaElement>(null)
  const [choosing, setChoosing] = useState(false)
  // The picked image waits until the picker has closed. The picker gives the focus back to
  // its opener when it closes, so the text area must take the focus after that.
  const picked = useRef<MediaAdmin | null>(null)
  const wasChoosing = useRef(false)
  const caret = useRef<number | null>(null)

  useEffect(() => {
    if (choosing) {
      wasChoosing.current = true
      return
    }
    const area = textarea.current
    if (!wasChoosing.current || area === null) {
      return
    }
    wasChoosing.current = false
    area.focus()
    const media = picked.current
    if (media === null) {
      return
    }
    picked.current = null
    // The text is typed after this effect ends. Typed inside an effect, the input events are
    // nested in React's own work, and React puts the old value back between them: the
    // undo history of the browser is lost.
    const timer = window.setTimeout(() => {
      if (!area.isConnected) {
        return
      }
      const result = insertImage(
        area.value,
        area.selectionStart,
        area.selectionEnd,
        imageMarkdown(media.altDefault, media.id),
      )
      if (typeIntoFocusedField(result.inserted)) {
        area.setSelectionRange(result.cursor, result.cursor)
      } else {
        caret.current = result.cursor
        onChange(result.text)
      }
      onImageInserted?.(toMediaRef(media))
    }, 0)
    return () => window.clearTimeout(timer)
  }, [choosing])

  // React writes the new value back into the text area, which moves the caret to the end.
  useLayoutEffect(() => {
    const area = textarea.current
    if (caret.current !== null && area !== null) {
      area.setSelectionRange(caret.current, caret.current)
      caret.current = null
    }
  }, [value])

  return (
    <>
      <EditorField
        id={id}
        label={label}
        value={value}
        error={error}
        onChange={onChange}
        rows={rows}
        monospace
        inputRef={textarea}
        toolbar={
          <button type="button" className="admin-button" disabled={disabled} onClick={() => setChoosing(true)}>
            Chèn ảnh
          </button>
        }
      />
      {choosing && (
        <MediaPicker
          onClose={() => setChoosing(false)}
          onSelect={(media) => {
            picked.current = media
            setChoosing(false)
          }}
        />
      )}
    </>
  )
}

/**
 * Types the text into the focused field the way a user would, so the undo of the browser
 * can take it back. Returns false when the browser cannot do it.
 */
function typeIntoFocusedField(text: string): boolean {
  return typeof document.execCommand === 'function' && document.execCommand('insertText', false, text)
}
