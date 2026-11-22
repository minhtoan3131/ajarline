import {
  useEffect,
  useId,
  useRef,
  type KeyboardEvent,
  type MouseEvent,
  type ReactNode,
  type RefObject,
} from 'react'
import { createPortal } from 'react-dom'

const FOCUSABLE =
  'a[href], button:not([disabled]), input:not([disabled]), textarea:not([disabled]), select:not([disabled]), [tabindex]:not([tabindex="-1"])'

const DEFAULT_CLOSE_LABEL = 'Đóng'

export type AdminDialogSize = 'small' | 'medium' | 'large' | 'full'

export interface AdminDialogProps {
  /** Shown in the title bar. It also names the dialog for screen readers. */
  title: string
  /** The user wants to close: the × button or Escape. */
  onClose: () => void
  role?: 'dialog' | 'alertdialog'
  size?: AdminDialogSize
  /** A press on the dim area closes the dialog. Off by default, so a missed click does not drop typed text. */
  closeOnBackdrop?: boolean
  /** Locks the × button and Escape, for example while a request runs. */
  closeDisabled?: boolean
  /** Element that gets focus when the dialog opens. Default is the × button. */
  initialFocus?: RefObject<HTMLElement | null>
  closeLabel?: string
  /** Id of the element that describes the dialog, for an alert dialog. */
  descriptionId?: string
  children: ReactNode
}

/**
 * Modal dialog of the Admin area. It does not change the URL or call the server.
 * Focus stays inside while it is open and returns to the opener on close.
 * The close rule belongs to the caller: this frame only reports that the user wants to close.
 */
export function AdminDialog({
  title,
  onClose,
  role = 'dialog',
  size = 'medium',
  closeOnBackdrop = false,
  closeDisabled = false,
  initialFocus,
  closeLabel = DEFAULT_CLOSE_LABEL,
  descriptionId,
  children,
}: AdminDialogProps) {
  const panelRef = useRef<HTMLDivElement>(null)
  const closeRef = useRef<HTMLButtonElement>(null)
  const titleId = useId()

  // Runs once, when the dialog opens.
  useEffect(() => {
    const opener = document.activeElement instanceof HTMLElement ? document.activeElement : null
    document.body.classList.add('scroll-locked')
    // A locked × button cannot take focus, so the panel itself is the last choice.
    const target = initialFocus?.current ?? (closeDisabled ? null : closeRef.current) ?? panelRef.current
    target?.focus()
    return () => {
      document.body.classList.remove('scroll-locked')
      opener?.focus()
    }
  }, [])

  function handleKeyDown(event: KeyboardEvent<HTMLDivElement>) {
    if (event.key === 'Escape') {
      event.stopPropagation()
      if (!closeDisabled) {
        onClose()
      }
      return
    }
    if (event.key === 'Tab') {
      keepFocusInside(event)
    }
  }

  function keepFocusInside(event: KeyboardEvent<HTMLDivElement>) {
    const focusable = panelRef.current?.querySelectorAll<HTMLElement>(FOCUSABLE)
    if (focusable === undefined || focusable.length === 0) {
      return
    }
    const first = focusable[0]
    const last = focusable[focusable.length - 1]
    if (event.shiftKey && document.activeElement === first) {
      event.preventDefault()
      last.focus()
    } else if (!event.shiftKey && document.activeElement === last) {
      event.preventDefault()
      first.focus()
    }
  }

  function handleBackdropPress(event: MouseEvent<HTMLDivElement>) {
    // Only a press on the dim area closes; presses inside the panel do not.
    if (closeOnBackdrop && !closeDisabled && event.target === event.currentTarget) {
      onClose()
    }
  }

  // The root carries the token class, because the portal is outside .admin-scope.
  return createPortal(
    <div className="admin-layer admin-dialog-backdrop" onMouseDown={handleBackdropPress}>
      <div
        ref={panelRef}
        className={`admin-dialog admin-dialog-${size}`}
        role={role}
        aria-modal="true"
        aria-labelledby={titleId}
        aria-describedby={descriptionId}
        tabIndex={-1}
        onKeyDown={handleKeyDown}
      >
        <div className="admin-dialog-bar">
          <h2 id={titleId}>{title}</h2>
          <button
            ref={closeRef}
            type="button"
            className="admin-dialog-close"
            aria-label={closeLabel}
            disabled={closeDisabled}
            onClick={onClose}
          >
            ×
          </button>
        </div>
        <div className="admin-dialog-body">{children}</div>
      </div>
    </div>,
    document.body,
  )
}
