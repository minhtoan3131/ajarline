import { formatReaderShortDate } from '../lib/formatReaderDate'

/** Publish date and, when it is a different day, the update date. */
export function PublishDates({ publishedAt, updatedAt }: { publishedAt: string; updatedAt: string }) {
  const published = formatReaderShortDate(publishedAt)
  const updated = formatReaderShortDate(updatedAt)

  return (
    <p className="dates">
      <span>
        Xuất bản <time dateTime={publishedAt}>{published}</time>
      </span>
      {updated !== published && (
        <span>
          Cập nhật <time dateTime={updatedAt}>{updated}</time>
        </span>
      )}
    </p>
  )
}
