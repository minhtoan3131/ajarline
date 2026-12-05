/** What the library tells the Admin after something happened. */
export type MediaNotice =
  | { kind: 'uploaded' }
  | { kind: 'duplicate'; id: string }
  | { kind: 'deleted' }
  | { kind: 'missing' }

export function mediaNoticeText(notice: MediaNotice): string {
  switch (notice.kind) {
    case 'uploaded':
      return 'Đã tải ảnh lên.'
    case 'duplicate':
      return 'Ảnh này đã có trong thư viện nên hệ thống dùng bản cũ và bỏ qua thông tin vừa nhập.'
    case 'deleted':
      return 'Đã xóa ảnh khỏi thư viện.'
    case 'missing':
      return 'Ảnh không còn tồn tại. Danh sách đã được tải lại.'
  }
}

/**
 * Reads a notice from the state of a navigation. Only the two notices that
 * the detail page can send are accepted; anything else gives null.
 */
export function mediaNoticeFrom(state: unknown): MediaNotice | null {
  if (typeof state !== 'object' || state === null || !('notice' in state)) {
    return null
  }
  const notice = state.notice
  if (typeof notice !== 'object' || notice === null || !('kind' in notice)) {
    return null
  }
  const kind = notice.kind
  return kind === 'deleted' || kind === 'missing' ? { kind } : null
}
