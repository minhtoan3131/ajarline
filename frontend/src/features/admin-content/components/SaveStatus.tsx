/** One line that tells the Admin whether the form is saved. */
export function SaveStatus({ pending, dirty, saved }: { pending: string | null; dirty: boolean; saved: boolean }) {
  let text = 'Đã lưu mọi thay đổi'
  let tone = 'saved'
  if (pending === 'saving') {
    text = 'Đang lưu…'
    tone = 'saving'
  } else if (dirty) {
    text = 'Có thay đổi chưa lưu'
    tone = 'dirty'
  } else if (!saved) {
    text = 'Chưa có nội dung'
    tone = 'empty'
  }
  return (
    <p className={`article-save-status article-save-status-${tone}`} aria-live="polite">
      {text}
    </p>
  )
}
